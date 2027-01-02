package com.cbgm.sparrow.feature.membership.domain.model

import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata

/** A member's encrypted and signed group message, as Membership reads it. */
data class EncryptedGroupMessage(
    val version: Int,
    val groupId: String,
    val epoch: Int,
    val messageId: String,
    val sentAtEpochMilliseconds: Long,
    val profilePicture: ProfilePictureMetadata,
    val nonce: ByteArray,
    val ciphertext: ByteArray,
    val senderSignature: ByteArray
)
