package com.cbgm.sparrow.feature.attachments.data.datasource

import com.cbgm.sparrow.core.base.blob.data.model.EncryptedBlobReferenceDto
import com.cbgm.sparrow.core.crypto.blob.BlobCipher
import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.core.crypto.random.SecureRandomGenerator
import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.attachments.domain.model.PreparedAttachmentUpload
import com.cbgm.sparrow.feature.messaging.domain.model.BlobUpload
import com.cbgm.sparrow.feature.messaging.domain.model.StoredBlob
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** Encrypts attachment blobs for upload and opens downloaded ones; the transfer itself is messaging's. */
internal class BlobCipherDataSource(
    private val blobCipher: BlobCipher,
    private val cryptoHash: CryptoHash,
    private val secureRandomGenerator: SecureRandomGenerator
) {
    suspend fun prepareUpload(
        partId: String,
        plaintext: ByteArray,
        retentionMilliseconds: Long
    ): PreparedAttachmentUpload {
        require(plaintext.isNotEmpty()) { "Attachment blob must not be empty" }
        require(retentionMilliseconds > 0L) { "Blob retention must be positive" }

        val blobId = IdGenerator.generate(prefix = "blob")
        val readCapability = capability()
        val deleteCapability = capability()
        val uploadCapability = capability()
        val encrypted = blobCipher.encrypt(plaintext, associatedData(blobId)).getOrThrow()
        check(encrypted.ciphertext.size.toLong() <= MAX_BLOB_CIPHERTEXT_BYTES) {
            "Encrypted blob exceeds the supported client size"
        }
        val now = SystemClock.nowEpochMilliseconds()
        val effectiveRetentionMilliseconds =
            if (retentionMilliseconds >= CLOCK_SKEW_MARGIN_THRESHOLD_MILLISECONDS) {
                retentionMilliseconds - CLOCK_SKEW_MARGIN_MILLISECONDS
            } else {
                retentionMilliseconds
            }
        check(effectiveRetentionMilliseconds <= Long.MAX_VALUE - now) {
            "Blob retention overflows its expiry"
        }
        return PreparedAttachmentUpload(
            partId = partId,
            upload =
                BlobUpload(
                    blobId = blobId,
                    ciphertext = encrypted.ciphertext,
                    readCapabilitySha256 = cryptoHash.sha256(readCapability.encodeToByteArray()).hex(),
                    deleteCapabilitySha256 = cryptoHash.sha256(deleteCapability.encodeToByteArray()).hex(),
                    uploadCapability = uploadCapability,
                    uploadCapabilitySha256 = cryptoHash.sha256(uploadCapability.encodeToByteArray()).hex(),
                    expiresAtEpochMilliseconds = now + effectiveRetentionMilliseconds
                ),
            readCapability = readCapability,
            deleteCapability = deleteCapability,
            encryptionKey = encrypted.key,
            nonce = encrypted.nonce,
            ciphertextSha256 = cryptoHash.sha256(encrypted.ciphertext)
        )
    }

    /** The blob reference of [prepared] once the node stored it as [stored]. */
    fun storedReference(
        prepared: PreparedAttachmentUpload,
        stored: StoredBlob
    ): EncryptedBlobReferenceDto =
        EncryptedBlobReferenceDto(
            nodeId = stored.nodeId,
            blobId = prepared.upload.blobId,
            readCapability = prepared.readCapability,
            ciphertextByteSize = prepared.upload.ciphertext.size.toLong(),
            expiresAtEpochMilliseconds = stored.expiresAtEpochMilliseconds,
            encryptionKey = prepared.encryptionKey,
            nonce = prepared.nonce,
            ciphertextSha256 = prepared.ciphertextSha256
        )

    /** The plaintext of a blob downloaded for [reference]; throws when the ciphertext is not the one referenced. */
    suspend fun open(
        reference: EncryptedBlobReferenceDto,
        ciphertext: ByteArray
    ): ByteArray {
        check(cryptoHash.sha256(ciphertext).contentEquals(reference.ciphertextSha256)) {
            "Blob ciphertext hash mismatch"
        }
        return blobCipher
            .decrypt(
                ciphertext = ciphertext,
                key = reference.encryptionKey,
                nonce = reference.nonce,
                associatedData = associatedData(reference.blobId)
            ).getOrThrow()
    }

    @OptIn(ExperimentalEncodingApi::class)
    private suspend fun capability(): String =
        Base64.encode(
            secureRandomGenerator.generateBytes(CAPABILITY_BYTES).getOrThrow()
        )

    private fun associatedData(blobId: String): ByteArray =
        "sparrow.blob.v1:$blobId".encodeToByteArray()

    private fun ByteArray.hex(): String =
        joinToString(separator = "") { byte ->
            val value = byte.toInt() and 0xff
            HEX[value ushr 4].toString() + HEX[value and 0x0f]
        }

    private companion object {
        const val CLOCK_SKEW_MARGIN_MILLISECONDS = 5L * 60L * 1_000L
        const val CLOCK_SKEW_MARGIN_THRESHOLD_MILLISECONDS = 24L * 60L * 60L * 1_000L
        const val CAPABILITY_BYTES = 32
        const val MAX_BLOB_CIPHERTEXT_BYTES = 128L * 1024L * 1024L
        const val HEX = "0123456789abcdef"
    }
}
