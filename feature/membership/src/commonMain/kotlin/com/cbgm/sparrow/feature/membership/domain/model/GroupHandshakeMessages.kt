package com.cbgm.sparrow.feature.membership.domain.model

import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata

/** The owner's signed offer to join a group. */
data class GroupInvite(
    override val packetId: String,
    val version: Int,
    val invitationId: String,
    val groupId: String,
    val title: String,
    val createdAtEpochMilliseconds: Long,
    val expiresAtEpochMilliseconds: Long,
    val profilePicture: ProfilePictureMetadata,
    val challenge: ByteArray,
    val ownerEncryptionPublicKey: ByteArray,
    val ownerSigningPublicKey: ByteArray,
    val ownerSignature: ByteArray
) : OutgoingGroupMessage

/** The invited member's signed confirmation that an offer arrived. */
data class GroupInviteReceipt(
    override val packetId: String,
    val version: Int,
    val invitationId: String,
    val groupId: String,
    val challenge: ByteArray,
    val memberSigningPublicKey: ByteArray,
    val receivedAtEpochMilliseconds: Long,
    val memberSignature: ByteArray
) : OutgoingGroupMessage

/** The invited member's signed answer that they join. */
data class GroupJoinRequest(
    override val packetId: String,
    val version: Int,
    val invitationId: String,
    val groupId: String,
    val profilePicture: ProfilePictureMetadata,
    val challenge: ByteArray,
    val memberEncryptionPublicKey: ByteArray,
    val memberSigningPublicKey: ByteArray,
    val memberSignature: ByteArray
) : OutgoingGroupMessage

/** The invited member's signed answer that they do not join. */
data class GroupInviteDecline(
    override val packetId: String,
    val version: Int,
    val invitationId: String,
    val groupId: String,
    val challenge: ByteArray,
    val memberSigningPublicKey: ByteArray,
    val memberSignature: ByteArray
) : OutgoingGroupMessage
