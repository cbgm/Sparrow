package com.cbgm.sparrow.feature.backup.data.archive

import okio.Buffer
import okio.BufferedSink
import okio.BufferedSource
import okio.Source

/**
 * The decrypted content of a backup file: named entries one after another. Each entry is its name (UTF-8, length
 * first) followed by chunks of `length (4 bytes) + bytes`, closed by a chunk of length 0, so an entry can be written
 * while it is read without knowing its size in advance.
 */
internal object BackupArchiveFormat {
    const val MANIFEST = "manifest"
    const val IDENTITY_KEYS = "identity-keys"
    const val GROUP_KEYS = "group-keys"
    const val PREFERENCES = "preferences"
    const val DATABASE_KEY = "database-key"
    const val DATABASE = "database"
    const val FILE_PREFIX = "file:"

    private const val CHUNK_BYTES = 64 * 1024
    private const val MAX_NAME_BYTES = 4096

    fun BufferedSink.writeEntry(name: String, bytes: ByteArray) = writeEntry(name, Buffer().write(bytes))

    fun BufferedSink.writeEntry(name: String, content: Source) {
        val encodedName = name.encodeToByteArray()
        require(encodedName.size in 1..MAX_NAME_BYTES) { "Invalid backup entry name" }
        writeShort(encodedName.size)
        write(encodedName)
        val chunk = Buffer()
        while (true) {
            val read = content.read(chunk, CHUNK_BYTES.toLong())
            if (read <= 0L) break
            writeInt(read.toInt())
            write(chunk, read)
        }
        writeInt(0)
    }

    /** The next entry's name, or null when the archive ends here. */
    fun BufferedSource.readEntryName(): String? {
        if (exhausted()) return null
        val length = readShort().toInt() and 0xFFFF
        require(length in 1..MAX_NAME_BYTES) { "Invalid backup entry name" }
        return readUtf8(length.toLong())
    }

    /** Streams the current entry's content into [sink]; [maxBytes] guards entries that must stay small. */
    fun BufferedSource.readEntryContent(sink: BufferedSink, maxBytes: Long = Long.MAX_VALUE) {
        var total = 0L
        while (true) {
            val length = readInt()
            if (length == 0) return
            require(length in 1..CHUNK_BYTES) { "Invalid backup entry" }
            total += length
            require(total <= maxBytes) { "Backup entry is too large" }
            sink.write(this, length.toLong())
        }
    }

    fun BufferedSource.readEntryBytes(maxBytes: Long): ByteArray = Buffer().also { readEntryContent(it, maxBytes) }.readByteArray()
}
