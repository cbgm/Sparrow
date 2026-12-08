package com.cbgm.sparrow.data.database.security

import okio.Buffer
import okio.FileHandle
import okio.FileMetadata
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Sink
import okio.Source
import okio.Timeout
import okio.buffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Sparrow's private files at rest: every file written through this file system is encrypted, reads decrypt.
 *
 * Format: `SPRF`, version, 16-byte salt, then chunks of up to 64 KiB, each AES-256-GCM under a per-file key
 * (HMAC-SHA256 of the file key and the salt). The nonce is the chunk number; the associated data is the chunk number
 * and whether it is the last chunk, so reordered, swapped or cut-off chunks fail. Chunks allow random access
 * ([openReadOnly]) for video and audio players.
 *
 * Files without the header (from older versions, or never written through here) are read as they are.
 * [fileKey] waits until the database key is unlocked, like the database.
 */
class EncryptedFileSystem(
    delegate: FileSystem,
    private val fileKey: () -> ByteArray
) : ForwardingFileSystem(delegate) {
    /** True when [file] is stored in this encrypted format. */
    fun isEncrypted(file: Path): Boolean {
        val metadata = delegate.metadataOrNull(file) ?: return false
        if (!metadata.isRegularFile || (metadata.size ?: 0L) < HEADER_SIZE) return false
        val header = delegate.read(file) { readByteArray(MAGIC.size.toLong() + 1) }
        return header.copyOfRange(0, MAGIC.size).contentEquals(MAGIC) && header[MAGIC.size] == VERSION
    }

    override fun source(file: Path): Source {
        if (!isEncrypted(file)) return delegate.source(file)
        val handle = openReadOnly(file)
        // The handle closes once the source is closed.
        return handle.source().also { handle.close() }
    }

    override fun openReadOnly(file: Path): FileHandle {
        if (!isEncrypted(file)) return delegate.openReadOnly(file)
        val encrypted = delegate.openReadOnly(file)
        return try {
            DecryptingFileHandle(encrypted, fileKey())
        } catch (error: Throwable) {
            encrypted.close()
            throw error
        }
    }

    override fun sink(file: Path, mustCreate: Boolean): Sink = EncryptingSink(delegate.sink(file, mustCreate), fileKey())

    override fun appendingSink(file: Path, mustExist: Boolean): Sink {
        val size = delegate.metadataOrNull(file)?.size ?: 0L
        if (size > 0L) throw IOException("Encrypted files cannot be appended to")
        return sink(file, mustCreate = false)
    }

    override fun openReadWrite(file: Path, mustCreate: Boolean, mustExist: Boolean): FileHandle =
        throw IOException("Encrypted files cannot be opened for writing")

    override fun metadataOrNull(path: Path): FileMetadata? {
        val metadata = delegate.metadataOrNull(path) ?: return null
        if (!metadata.isRegularFile || !isEncrypted(path)) return metadata
        return metadata.copy(size = plaintextSize(requireNotNull(metadata.size)))
    }

    private class EncryptingSink(
        private val output: Sink,
        fileKey: ByteArray
    ) : Sink {
        private val salt = ByteArray(SALT_SIZE).also(SecureRandom()::nextBytes)
        private val key = perFileKey(fileKey, salt)
        private val pending = Buffer()
        private var chunkIndex = 0L
        private var closed = false

        init {
            output.write(Buffer().write(MAGIC).writeByte(VERSION.toInt()).write(salt), HEADER_SIZE.toLong())
        }

        override fun write(source: Buffer, byteCount: Long) {
            check(!closed) { "closed" }
            pending.write(source, byteCount)
            // Keep at least one byte back: the last chunk is only known at close.
            while (pending.size > CHUNK_SIZE) writeChunk(pending.readByteArray(CHUNK_SIZE.toLong()), last = false)
        }

        override fun flush() = output.flush()

        override fun timeout(): Timeout = output.timeout()

        override fun close() {
            if (closed) return
            closed = true
            try {
                writeChunk(pending.readByteArray(), last = true)
                output.flush()
            } finally {
                output.close()
                key.fill(0)
            }
        }

        private fun writeChunk(plaintext: ByteArray, last: Boolean) {
            val ciphertext = chunkCipher(Cipher.ENCRYPT_MODE, key, chunkIndex, last).doFinal(plaintext)
            plaintext.fill(0)
            output.write(Buffer().write(ciphertext), ciphertext.size.toLong())
            chunkIndex++
        }
    }

    private class DecryptingFileHandle(
        private val encrypted: FileHandle,
        fileKey: ByteArray
    ) : FileHandle(readWrite = false) {
        private val encryptedSize = encrypted.size()
        private val chunkCount = chunkCount(encryptedSize)
        private val plaintextSize = plaintextSize(encryptedSize)
        private val key: ByteArray
        private var cachedIndex = -1L
        private var cachedChunk = ByteArray(0)

        init {
            val header = ByteArray(HEADER_SIZE)
            check(encrypted.read(0L, header, 0, HEADER_SIZE) == HEADER_SIZE) { "Encrypted file header is incomplete" }
            key = perFileKey(fileKey, header.copyOfRange(MAGIC.size + 1, HEADER_SIZE))
        }

        override fun protectedRead(fileOffset: Long, array: ByteArray, arrayOffset: Int, byteCount: Int): Int {
            if (fileOffset >= plaintextSize) return -1
            val index = fileOffset / CHUNK_SIZE
            val chunk = chunk(index)
            val offsetInChunk = (fileOffset - index * CHUNK_SIZE).toInt()
            val count = minOf(byteCount, chunk.size - offsetInChunk)
            chunk.copyInto(array, arrayOffset, offsetInChunk, offsetInChunk + count)
            return count
        }

        override fun protectedSize(): Long = plaintextSize

        override fun protectedWrite(fileOffset: Long, array: ByteArray, arrayOffset: Int, byteCount: Int) =
            throw IOException("read-only")

        override fun protectedFlush() = throw IOException("read-only")

        override fun protectedResize(size: Long) = throw IOException("read-only")

        override fun protectedClose() {
            cachedChunk.fill(0)
            key.fill(0)
            encrypted.close()
        }

        private fun chunk(index: Long): ByteArray {
            if (index == cachedIndex) return cachedChunk
            val start = HEADER_SIZE + index * ENCRYPTED_CHUNK_SIZE
            val length = minOf(ENCRYPTED_CHUNK_SIZE.toLong(), encryptedSize - start).toInt()
            val ciphertext = ByteArray(length)
            // Throws EOFException (an IOException) when the file is shorter than its size said.
            encrypted.source(start).buffer().use { source -> source.readFully(ciphertext) }
            val plaintext = try {
                chunkCipher(Cipher.DECRYPT_MODE, key, index, last = index == chunkCount - 1).doFinal(ciphertext)
            } catch (error: GeneralSecurityException) {
                throw IOException("Encrypted file is damaged or was changed", error)
            }
            cachedChunk.fill(0)
            cachedIndex = index
            cachedChunk = plaintext
            return plaintext
        }
    }

    private companion object {
        val MAGIC = "SPRF".encodeToByteArray()
        const val VERSION: Byte = 1
        const val SALT_SIZE = 16
        val HEADER_SIZE = MAGIC.size + 1 + SALT_SIZE
        const val CHUNK_SIZE = 64 * 1024
        const val TAG_SIZE = 16
        const val ENCRYPTED_CHUNK_SIZE = CHUNK_SIZE + TAG_SIZE
        const val NONCE_SIZE = 12
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val HMAC = "HmacSHA256"

        fun chunkCount(encryptedSize: Long): Long {
            val body = encryptedSize - HEADER_SIZE
            if (body < TAG_SIZE) throw IOException("Encrypted file is truncated")
            return (body + ENCRYPTED_CHUNK_SIZE - 1) / ENCRYPTED_CHUNK_SIZE
        }

        fun plaintextSize(encryptedSize: Long): Long =
            encryptedSize - HEADER_SIZE - chunkCount(encryptedSize) * TAG_SIZE

        fun perFileKey(fileKey: ByteArray, salt: ByteArray): ByteArray =
            Mac.getInstance(HMAC).run {
                init(SecretKeySpec(fileKey, HMAC))
                doFinal(salt)
            }

        fun chunkCipher(mode: Int, key: ByteArray, index: Long, last: Boolean): Cipher {
            val nonce = ByteArray(NONCE_SIZE)
            for (byte in 0 until Long.SIZE_BYTES) {
                nonce[NONCE_SIZE - 1 - byte] = (index ushr (byte * Byte.SIZE_BITS)).toByte()
            }
            val associatedData = nonce + byteArrayOf(if (last) 1 else 0)
            return Cipher.getInstance(TRANSFORMATION).apply {
                init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_SIZE * Byte.SIZE_BITS, nonce))
                updateAAD(associatedData)
            }
        }
    }
}
