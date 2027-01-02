package com.cbgm.sparrow.feature.membership.data.dto

import com.cbgm.sparrow.core.base.serialization.ByteArrayAsBase64Serializer
import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How a pending [com.cbgm.sparrow.feature.membership.domain.model.OutgoingGroupMessage] is stored until it leaves. */
@Serializable
internal sealed interface PendingGroupMessageDto {
    @Serializable
    @SerialName("invite")
    class Invite(
        val packetId: String,
        val version: Int,
        val invitationId: String,
        val groupId: String,
        val title: String,
        val createdAtEpochMilliseconds: Long,
        val expiresAtEpochMilliseconds: Long,
        val profilePicture: ProfilePictureMetadata,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val challenge: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val ownerEncryptionPublicKey: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val ownerSigningPublicKey: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val ownerSignature: ByteArray
    ) : PendingGroupMessageDto

    @Serializable
    @SerialName("invite_receipt")
    class InviteReceipt(
        val packetId: String,
        val version: Int,
        val invitationId: String,
        val groupId: String,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val challenge: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val memberSigningPublicKey: ByteArray,
        val receivedAtEpochMilliseconds: Long,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val memberSignature: ByteArray
    ) : PendingGroupMessageDto

    @Serializable
    @SerialName("join_request")
    class JoinRequest(
        val packetId: String,
        val version: Int,
        val invitationId: String,
        val groupId: String,
        val profilePicture: ProfilePictureMetadata,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val challenge: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val memberEncryptionPublicKey: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val memberSigningPublicKey: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val memberSignature: ByteArray
    ) : PendingGroupMessageDto

    @Serializable
    @SerialName("invite_decline")
    class InviteDecline(
        val packetId: String,
        val version: Int,
        val invitationId: String,
        val groupId: String,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val challenge: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val memberSigningPublicKey: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val memberSignature: ByteArray
    ) : PendingGroupMessageDto
}
