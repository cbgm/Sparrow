package com.cbgm.sparrow.feature.membership.data.mapper

import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.core.util.bytes.ByteArrays

/** Protocol v1 confirmation; changing the encoding invalidates persisted group handshakes. */
internal object GroupKeyConfirmationMapper {
    private val domain = "sparrow.group-key-confirmation.v1".encodeToByteArray()

    fun create(cryptoHash: CryptoHash, groupId: String, epoch: Int, groupKey: ByteArray): ByteArray {
        require(groupId.isNotBlank()) { "Group ID must not be blank" }
        require(epoch > 0) { "Group epoch must be positive" }
        require(groupKey.isNotEmpty()) { "Group key must not be empty" }
        return cryptoHash.sha256(
            ByteArrays.concatenate(
                domain,
                ByteArrays.withLengthPrefix(groupKey),
                ByteArrays.withLengthPrefix(groupId.encodeToByteArray()),
                ByteArrays.encodeInt(epoch)
            )
        )
    }
}
