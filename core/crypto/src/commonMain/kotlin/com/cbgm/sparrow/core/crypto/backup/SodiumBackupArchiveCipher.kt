package com.cbgm.sparrow.core.crypto.backup

import com.cbgm.sparrow.core.crypto.SodiumRuntime
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.ionspin.kotlin.crypto.pwhash.PasswordHash
import com.ionspin.kotlin.crypto.pwhash.crypto_pwhash_SALTBYTES
import com.ionspin.kotlin.crypto.pwhash.crypto_pwhash_argon2id_ALG_ARGON2ID13
import com.ionspin.kotlin.crypto.secretstream.SecretStream
import com.ionspin.kotlin.crypto.secretstream.SecretStreamCorruptedOrTamperedDataException
import com.ionspin.kotlin.crypto.secretstream.SecretStreamState
import com.ionspin.kotlin.crypto.secretstream.crypto_secretstream_xchacha20poly1305_ABYTES
import com.ionspin.kotlin.crypto.secretstream.crypto_secretstream_xchacha20poly1305_HEADERBYTES
import com.ionspin.kotlin.crypto.secretstream.crypto_secretstream_xchacha20poly1305_KEYBYTES
import com.ionspin.kotlin.crypto.secretstream.crypto_secretstream_xchacha20poly1305_TAG_FINAL
import com.ionspin.kotlin.crypto.secretstream.crypto_secretstream_xchacha20poly1305_TAG_MESSAGE
import com.ionspin.kotlin.crypto.util.LibsodiumRandom
import okio.Buffer
import okio.ByteString.Companion.encodeUtf8
import okio.Sink
import okio.Source
import okio.Timeout
import okio.buffer

/**
 * File layout: magic, format version, Argon2id salt and limits, the secret-stream header, then frames of
 * `length (4 bytes) + ciphertext`, each frame one secret-stream message of at most [CHUNK_BYTES]. The last frame
 * carries the FINAL tag, so a file cut off at a frame boundary is detected as well.
 */
@OptIn(ExperimentalUnsignedTypes::class)
class SodiumBackupArchiveCipher : BackupArchiveCipher {
    override suspend fun encryptingSink(sink: Sink, password: CharArray): Sink {
        require(password.size >= BackupArchiveCipher.MIN_PASSWORD_LENGTH) {
            "Use at least ${BackupArchiveCipher.MIN_PASSWORD_LENGTH} characters for the backup password"
        }
        SodiumRuntime.initialize().getOrThrow()
        val salt = LibsodiumRandom.buf(crypto_pwhash_SALTBYTES)
        val key = deriveKey(password, salt, OPS_LIMIT, MEM_LIMIT)
        val stateAndHeader = try {
            SecretStream.xChaCha20Poly1305InitPush(key)
        } finally {
            key.fill(0u)
        }
        val out = sink.buffer()
        out.write(MAGIC)
        out.writeByte(FORMAT_VERSION)
        out.write(salt.toByteArray())
        out.writeLong(OPS_LIMIT.toLong())
        out.writeInt(MEM_LIMIT)
        out.write(stateAndHeader.header.toByteArray())
        return EncryptingSink(out, stateAndHeader.state)
    }

    override suspend fun decryptingSource(source: Source, password: CharArray): Source {
        SodiumRuntime.initialize().getOrThrow()
        val input = source.buffer()
        val magic = safeSuspendCall(logFailure = false) { input.readByteString(MAGIC.size.toLong()) }.getOrNull()
        if (magic != MAGIC) throw BackupCorruptedException("This is not a Sparrow backup")
        val version = input.readByte().toInt()
        if (version != FORMAT_VERSION) throw BackupCorruptedException("Unsupported backup format $version")
        val salt = input.readByteArray(crypto_pwhash_SALTBYTES.toLong()).toUByteArray()
        val opsLimit = input.readLong().toULong()
        val memLimit = input.readInt()
        if (opsLimit !in 1uL..MAX_OPS_LIMIT || memLimit !in 1..MAX_MEM_LIMIT) {
            throw BackupCorruptedException("Backup key parameters are out of range")
        }
        val header = input.readByteArray(crypto_secretstream_xchacha20poly1305_HEADERBYTES.toLong()).toUByteArray()
        val key = deriveKey(password, salt, opsLimit, memLimit)
        val state = try {
            SecretStream.xChaCha20Poly1305InitPull(key, header).state
        } finally {
            key.fill(0u)
        }
        return DecryptingSource(input, state)
    }

    override fun isArchive(header: ByteArray): Boolean =
        header.size >= MAGIC.size && MAGIC.rangeEquals(0, header, 0, MAGIC.size)

    private fun deriveKey(password: CharArray, salt: UByteArray, opsLimit: ULong, memLimit: Int): UByteArray =
        PasswordHash.pwhash(
            outputLength = crypto_secretstream_xchacha20poly1305_KEYBYTES,
            password = password.concatToString(),
            salt = salt,
            opsLimit = opsLimit,
            memLimit = memLimit,
            algorithm = crypto_pwhash_argon2id_ALG_ARGON2ID13
        )

    private class EncryptingSink(
        private val out: okio.BufferedSink,
        private val state: SecretStreamState
    ) : Sink {
        private val pending = Buffer()
        private var closed = false

        override fun write(source: Buffer, byteCount: Long) {
            check(!closed) { "Backup stream is closed" }
            pending.write(source, byteCount)
            while (pending.size >= CHUNK_BYTES) pushFrame(pending.readByteArray(CHUNK_BYTES.toLong()), final = false)
        }

        override fun flush() = out.flush()

        override fun timeout(): Timeout = out.timeout()

        override fun close() {
            if (closed) return
            closed = true
            pushFrame(pending.readByteArray(), final = true)
            out.close()
        }

        private fun pushFrame(plaintext: ByteArray, final: Boolean) {
            val tag = if (final) crypto_secretstream_xchacha20poly1305_TAG_FINAL else crypto_secretstream_xchacha20poly1305_TAG_MESSAGE
            val ciphertext = SecretStream.xChaCha20Poly1305Push(state, plaintext.toUByteArray(), tag = tag.toUByte())
            plaintext.fill(0)
            out.writeInt(ciphertext.size)
            out.write(ciphertext.toByteArray())
        }
    }

    private class DecryptingSource(
        private val input: okio.BufferedSource,
        private val state: SecretStreamState
    ) : Source {
        private val plain = Buffer()
        private var finished = false
        private var firstFrame = true

        override fun read(sink: Buffer, byteCount: Long): Long {
            while (plain.size == 0L && !finished) pullFrame()
            if (plain.size == 0L) return -1L
            return plain.read(sink, minOf(byteCount, plain.size))
        }

        override fun timeout(): Timeout = input.timeout()

        override fun close() = input.close()

        private fun pullFrame() {
            if (input.exhausted()) throw BackupCorruptedException("The backup file is incomplete")
            val length = input.readInt()
            if (length !in crypto_secretstream_xchacha20poly1305_ABYTES..CHUNK_BYTES + crypto_secretstream_xchacha20poly1305_ABYTES) {
                throw BackupCorruptedException("The backup file is damaged")
            }
            if (!input.request(length.toLong())) throw BackupCorruptedException("The backup file is incomplete")
            val decrypted = try {
                SecretStream.xChaCha20Poly1305Pull(state, input.readByteArray(length.toLong()).toUByteArray())
            } catch (_: SecretStreamCorruptedOrTamperedDataException) {
                // The first frame is the only place a wrong password shows; later failures mean damage.
                if (firstFrame) throw BackupPasswordException() else throw BackupCorruptedException("The backup file is damaged")
            }
            firstFrame = false
            plain.write(decrypted.decryptedData.toByteArray())
            if (decrypted.tag.toInt() == crypto_secretstream_xchacha20poly1305_TAG_FINAL) {
                finished = true
                if (!input.exhausted()) throw BackupCorruptedException("The backup file has unexpected data after its end")
            }
        }
    }

    private companion object {
        val MAGIC = "SPARROWB".encodeUtf8()
        const val FORMAT_VERSION = 1
        const val CHUNK_BYTES = 64 * 1024

        // Argon2id with 64 MiB and 3 passes: a few seconds on a phone, expensive for guessing.
        val OPS_LIMIT = 3uL
        const val MEM_LIMIT = 64 * 1024 * 1024
        val MAX_OPS_LIMIT = 10uL
        const val MAX_MEM_LIMIT = 256 * 1024 * 1024
    }
}
