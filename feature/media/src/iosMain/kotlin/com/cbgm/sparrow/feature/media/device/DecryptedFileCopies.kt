@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.cbgm.sparrow.feature.media.device

import com.cbgm.sparrow.core.util.id.IdGenerator
import okio.BufferedSink
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import okio.use
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionComplete
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSTemporaryDirectory

/**
 * Short-lived decrypted copies of Sparrow's encrypted files, for the iOS players and viewers that only read a file by
 * its address (the video player, the file preview). They live in the app's private temporary folder, readable only
 * while the phone is unlocked, and are deleted after use and at every app start.
 */
internal object DecryptedFileCopies {
    private val folder: Path get() = NSTemporaryDirectory().toPath() / FOLDER_NAME

    /** Decrypts [source] through [fileSystem] into a new copy named after [fileName], whose extension iOS goes by. */
    fun create(fileSystem: FileSystem, source: Path, fileName: String): Path =
        create(fileName) { output -> fileSystem.source(source).use { input -> output.writeAll(input) } }

    /** A copy of [bytes] that are already decrypted in memory, named after [fileName]. */
    fun create(bytes: ByteArray, fileName: String): Path = create(fileName) { output -> output.write(bytes) }

    private fun create(fileName: String, write: (BufferedSink) -> Unit): Path {
        FileSystem.SYSTEM.createDirectories(folder)
        val safeName = fileName.substringAfterLast('/').ifBlank { "file" }
        val copy = folder / "${IdGenerator.generate(prefix = "copy")}-$safeName"
        try {
            FileSystem.SYSTEM.write(copy) { }
            NSFileManager.defaultManager.setAttributes(
                mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionComplete),
                ofItemAtPath = copy.toString(),
                error = null
            )
            FileSystem.SYSTEM.sink(copy).buffer().use(write)
        } catch (error: Throwable) {
            delete(copy)
            throw error
        }
        return copy
    }

    fun delete(copy: Path) = FileSystem.SYSTEM.delete(copy, mustExist = false)

    fun deleteAll() = FileSystem.SYSTEM.deleteRecursively(folder, mustExist = false)

    private const val FOLDER_NAME = "sparrow-decrypted"
}

/** Removes the decrypted copies a previous run left behind; called once at app start. */
fun deleteDecryptedFileCopies() = DecryptedFileCopies.deleteAll()

/** The file extension iOS needs to recognize a picture or video of [mimeType], or null when it is not known here. */
internal fun fileExtensionFor(mimeType: String): String? =
    when (mimeType.substringBefore(';').trim().lowercase()) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/heic" -> "heic"
        "image/gif" -> "gif"
        "image/webp" -> "webp"
        "video/mp4" -> "mp4"
        "video/quicktime" -> "mov"
        "video/x-m4v" -> "m4v"
        "video/3gpp" -> "3gp"
        else -> null
    }
