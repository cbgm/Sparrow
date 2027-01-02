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

    @Serializable
    class Member(
        val displayName: String?,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val encryptionPublicKey: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val signingPublicKey: ByteArray,
        val role: String,
        val phoneNumber: String?
    )

    @Serializable
    class MembershipChange(
        val reason: String,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val memberSigningPublicKey: ByteArray
    )

    @Serializable
    @SerialName("welcome")
    class Welcome(
        val packetId: String,
        val version: Int,
        val groupId: String,
        val title: String,
        val createdAtEpochMilliseconds: Long,
        val epoch: Int,
        val members: List<Member>,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val wrappedGroupKey: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val ownerSignature: ByteArray,
        val membershipChange: MembershipChange?
    ) : PendingGroupMessageDto

    @Serializable
    @SerialName("member_activation")
    class MemberActivation(
        val packetId: String,
        val version: Int,
        val groupId: String,
        val epoch: Int,
        val activationId: String,
        val member: Member,
        val activatedAtEpochMilliseconds: Long,
        val activationRound: Int,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val ownerSignature: ByteArray
    ) : PendingGroupMessageDto

    @Serializable
    @SerialName("member_activation_acknowledgement")
    class MemberActivationAcknowledgement(
        val packetId: String,
        val version: Int,
        val groupId: String,
        val epoch: Int,
        val activationPacketId: String,
        val activationId: String,
        val activationRound: Int,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val activatedMemberSigningPublicKey: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val acknowledgingMemberSigningPublicKey: ByteArray,
        val acknowledgedAtEpochMilliseconds: Long,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val memberSignature: ByteArray
    ) : PendingGroupMessageDto

    @Serializable
    @SerialName("ready_acknowledgement")
    class ReadyAcknowledgement(
        val packetId: String,
        val version: Int,
        val groupId: String,
        val epoch: Int,
        val welcomePacketId: String,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val keyConfirmation: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val memberSignature: ByteArray
    ) : PendingGroupMessageDto

    @Serializable
    @SerialName("leave_request")
    class LeaveRequest(
        val packetId: String,
        val version: Int,
        val invitationId: String,
        val groupId: String,
        val epoch: Int,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val challenge: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val memberSigningPublicKey: ByteArray,
        val requestedAtEpochMilliseconds: Long,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val memberSignature: ByteArray
    ) : PendingGroupMessageDto

    @Serializable
    @SerialName("member_removal")
    class MemberRemoval(
        val packetId: String,
        val version: Int,
        val invitationId: String,
        val groupId: String,
        val epoch: Int,
        val reason: String,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val challenge: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val removedMemberSigningPublicKey: ByteArray,
        val removedAtEpochMilliseconds: Long,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val ownerSignature: ByteArray
    ) : PendingGroupMessageDto

    @Serializable
    @SerialName("member_phone_number_change")
    class MemberPhoneNumberChange(
        val packetId: String,
        val version: Int,
        val groupId: String,
        val epoch: Int,
        val phoneNumber: String,
        val changedAtEpochMilliseconds: Long,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val memberSigningPublicKey: ByteArray,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val memberSignature: ByteArray
    ) : PendingGroupMessageDto

    @Serializable
    @SerialName("conversation_deletion")
    class ConversationDeletion(
        val packetId: String,
        val version: Int,
        val invitationId: String,
        val groupId: String,
        val epoch: Int,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val challenge: ByteArray,
        val deletedAtEpochMilliseconds: Long,
        @Serializable(with = ByteArrayAsBase64Serializer::class)
        val ownerSignature: ByteArray
    ) : PendingGroupMessageDto
}
