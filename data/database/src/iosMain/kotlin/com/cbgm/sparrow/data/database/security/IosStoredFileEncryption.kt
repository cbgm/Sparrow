package com.cbgm.sparrow.data.database.security

import com.cbgm.sparrow.core.util.coroutines.ioDispatcher
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.buffer
import okio.use

/**
 * Converts the plain files of older versions under [roots] into the encrypted format, one file at a time, like
 * AndroidStoredFileEncryption: write the encrypted copy, move the plain file aside, move the copy into place,
 * overwrite the plain file with zeros and delete it. A crash in between is finished at the next run. Flash storage may
 * keep old blocks internally; iOS Data Protection still encrypts them.
 */
internal class IosStoredFileEncryption(
    private val fileSystem: IosEncryptedFileSystem,
    private val roots: List<Path>
) : StoredFileEncryption {
    private val logger = SparrowLog.withTag("StoredFileEncryption")
    private val plain = FileSystem.SYSTEM

    override suspend fun encryptExistingFiles() {
        withContext(ioDispatcher) {
            var converted = 0
            roots.forEach { root ->
                val metadata = plain.metadataOrNull(root) ?: return@forEach
                val files = if (metadata.isDirectory) plain.listRecursively(root).toList() else listOf(root)
                // Interrupted conversions first: they decide which copy of a file stays.
                files.filter { file -> file.name.endsWith(PLAINTEXT_SUFFIX) }.forEach { backup ->
                    safeCall(logFailure = false) { finishInterrupted(backup) }
                        .onFailure { error -> logger.warn { "Could not finish a file encryption: ${error.message}" } }
                }
                files.forEach { file ->
                    safeCall(logFailure = false) { if (encrypt(file)) converted++ }
                        .onFailure { error -> logger.warn { "Could not encrypt a stored file: ${error.message}" } }
                }
            }
            if (converted > 0) logger.info { "Encrypted $converted stored files" }
        }
    }

    private fun encrypt(file: Path): Boolean {
        val name = file.name
        if (name.endsWith(PLAINTEXT_SUFFIX) || name.endsWith(TEMPORARY_SUFFIX)) return false
        if (name.endsWith(ENCRYPTING_SUFFIX)) {
            plain.delete(file, mustExist = false)
            return false
        }
        if (plain.metadataOrNull(file)?.isRegularFile != true || fileSystem.isEncrypted(file)) return false

        val encrypting = sibling(file, ENCRYPTING_SUFFIX)
        val backup = sibling(file, PLAINTEXT_SUFFIX)
        plain.source(file).use { input -> fileSystem.sink(encrypting).buffer().use { output -> output.writeAll(input) } }
        plain.atomicMove(file, backup)
        plain.atomicMove(encrypting, file)
        shred(backup)
        return true
    }

    private fun finishInterrupted(backup: Path) {
        val original = requireNotNull(backup.parent) / backup.name.removeSuffix(PLAINTEXT_SUFFIX)
        if (!plain.exists(original)) {
            val encrypting = sibling(original, ENCRYPTING_SUFFIX)
            plain.atomicMove(if (plain.exists(encrypting)) encrypting else backup, original)
        }
        if (plain.exists(backup)) shred(backup)
        encrypt(original)
    }

    private fun shred(file: Path) {
        plain.openReadWrite(file).use { handle ->
            val zeros = ByteArray(SHRED_CHUNK_SIZE)
            val length = handle.size()
            var offset = 0L
            while (offset < length) {
                val count = minOf(length - offset, zeros.size.toLong()).toInt()
                handle.write(offset, zeros, 0, count)
                offset += count
            }
            handle.flush()
        }
        plain.delete(file)
    }

    private fun sibling(file: Path, suffix: String): Path = requireNotNull(file.parent) / (file.name + suffix)

    private companion object {
        const val ENCRYPTING_SUFFIX = ".encrypting"
        const val TEMPORARY_SUFFIX = ".tmp"
        const val PLAINTEXT_SUFFIX = ".plaintext"
        const val SHRED_CHUNK_SIZE = 64 * 1024
    }
}
