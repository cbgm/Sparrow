@file:OptIn(ExperimentalUnsignedTypes::class, kotlinx.cinterop.ExperimentalForeignApi::class)

package com.cbgm.sparrow.feature.embedding.data.platform

import com.cbgm.sparrow.core.util.coroutines.ioDispatcher
import com.cbgm.sparrow.core.util.device.applicationSupportPath
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingModel
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import okio.use
import platform.CoreCrypto.CC_SHA256_CTX
import platform.CoreCrypto.CC_SHA256_DIGEST_LENGTH
import platform.CoreCrypto.CC_SHA256_Final
import platform.CoreCrypto.CC_SHA256_Init
import platform.CoreCrypto.CC_SHA256_Update

/**
 * The downloaded embedding model in Application Support, like AndroidLocalEmbeddingModelFiles: the model, its partial
 * download and the SHA-256 it was verified with. It stays a plain file (not encrypted like Sparrow's own files): it is
 * the public model, and MediaPipe reads it by its address.
 */
internal class IosLocalEmbeddingModelFiles {
    private val fileSystem = FileSystem.SYSTEM
    private val modelDirectory: Path get() = applicationSupportPath().toPath() / "semantic-search"
    val modelFile: Path get() = modelDirectory / LocalEmbeddingModel.MODEL_FILE_NAME
    val partialFile: Path get() = modelDirectory / "${LocalEmbeddingModel.MODEL_FILE_NAME}.download"
    private val hashFile: Path get() = modelDirectory / "${LocalEmbeddingModel.MODEL_FILE_NAME}.sha256"

    suspend fun isModelReady(): Boolean =
        withContext(ioDispatcher) {
            fileSystem.exists(modelFile) && fileSystem.exists(hashFile) && verifyStoredHash()
        }

    suspend fun deleteAll() {
        withContext(ioDispatcher) { fileSystem.deleteRecursively(modelDirectory, mustExist = false) }
    }

    fun ensureDirectory() = fileSystem.createDirectories(modelDirectory)

    fun promoteVerifiedDownload(sha256: String) {
        require(sha256 == LocalEmbeddingModel.MODEL_SHA256) {
            "Downloaded local embedding model SHA-256 does not match the pinned model"
        }
        check((fileSystem.metadataOrNull(partialFile)?.size ?: 0L) > 0L) { "Downloaded local embedding model is empty" }
        fileSystem.delete(modelFile, mustExist = false)
        fileSystem.atomicMove(partialFile, modelFile)
        fileSystem.write(hashFile) { writeUtf8(sha256) }
        check(verifyStoredHash()) { "Local embedding model integrity verification failed" }
    }

    fun requireVerifiedModelFile(): Path {
        check(fileSystem.exists(modelFile) && fileSystem.exists(hashFile) && verifyStoredHash()) {
            "Local embedding model is missing or failed integrity verification"
        }
        return modelFile
    }

    /** The file's SHA-256 in lower-case hex, read in chunks: the model is large. */
    fun sha256(file: Path): String =
        memScoped {
            val context = alloc<CC_SHA256_CTX>()
            CC_SHA256_Init(context.ptr)
            fileSystem.source(file).buffer().use { input ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (count > 0) buffer.usePinned { pinned -> CC_SHA256_Update(context.ptr, pinned.addressOf(0), count.toUInt()) }
                }
            }
            val digest = UByteArray(CC_SHA256_DIGEST_LENGTH)
            digest.usePinned { pinned -> CC_SHA256_Final(pinned.addressOf(0), context.ptr) }
            digest.joinToString(separator = "") { byte -> byte.toString(16).padStart(2, '0') }
        }

    private fun verifyStoredHash(): Boolean {
        val expected = safeCall(logFailure = false) { fileSystem.read(hashFile) { readUtf8() }.trim() }.getOrDefault("")
        if (expected != LocalEmbeddingModel.MODEL_SHA256 || !fileSystem.exists(modelFile)) return false
        return sha256(modelFile) == expected
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
