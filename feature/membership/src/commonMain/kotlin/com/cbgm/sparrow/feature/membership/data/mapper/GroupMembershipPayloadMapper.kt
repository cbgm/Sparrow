package com.cbgm.sparrow.feature.membership.data.mapper
import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.core.util.bytes.ByteArrays
import com.cbgm.sparrow.feature.membership.domain.model.GroupConversationDeletion
import com.cbgm.sparrow.feature.membership.domain.model.GroupInvite
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteDecline
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteReceipt
import com.cbgm.sparrow.feature.membership.domain.model.GroupJoinRequest
import com.cbgm.sparrow.feature.membership.domain.model.GroupLeaveRequest
import com.cbgm.sparrow.feature.membership.domain.model.GroupMember
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberActivation
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberActivationAcknowledgement
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPhoneNumberChange
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemoval
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipChange
import com.cbgm.sparrow.feature.membership.domain.model.GroupReadyAcknowledgement
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome

internal class GroupMembershipPayloadMapper {
    fun encodeConversationDeleted(deletion: GroupConversationDeletion): ByteArray =
        ByteArrays.concatenate(
            CONVERSATION_DELETED_DOMAIN,
            ByteArrays.encodeInt(deletion.version),
            encodeString(deletion.packetId),
            encodeString(deletion.invitationId),
            encodeString(deletion.groupId),
            ByteArrays.encodeInt(deletion.epoch),
            ByteArrays.withLengthPrefix(deletion.challenge),
            ByteArrays.encodeLong(deletion.deletedAtEpochMilliseconds)
        )

    fun encodeWelcome(welcome: GroupWelcome): ByteArray =
        ByteArrays.concatenate(
            WELCOME_DOMAIN,
            ByteArrays.encodeInt(welcome.version),
            encodeString(welcome.packetId),
            encodeString(welcome.groupId),
            encodeString(welcome.title),
            ByteArrays.encodeLong(welcome.createdAtEpochMilliseconds),
            ByteArrays.encodeInt(welcome.epoch),
            encodeMembers(welcome.members),
            ByteArrays.withLengthPrefix(welcome.wrappedGroupKey),
            welcome.membershipChange?.let(::encodeMembershipChange) ?: byteArrayOf()
        )

    fun encodeInvite(invite: GroupInvite): ByteArray =
        ByteArrays.concatenate(
            INVITE_DOMAIN,
            ByteArrays.encodeInt(invite.version),
            encodeString(invite.packetId),
            encodeString(invite.invitationId),
            encodeString(invite.groupId),
            encodeString(invite.title),
            ByteArrays.encodeLong(invite.createdAtEpochMilliseconds),
            ByteArrays.encodeLong(invite.expiresAtEpochMilliseconds),
            encodeProfilePicture(invite.profilePicture),
            ByteArrays.withLengthPrefix(invite.challenge),
            ByteArrays.withLengthPrefix(invite.ownerEncryptionPublicKey),
            ByteArrays.withLengthPrefix(invite.ownerSigningPublicKey)
        )

    fun encodeInviteReceived(receipt: GroupInviteReceipt): ByteArray =
        ByteArrays.concatenate(
            INVITE_RECEIVED_DOMAIN,
            ByteArrays.encodeInt(receipt.version),
            encodeString(receipt.packetId),
            encodeString(receipt.invitationId),
            encodeString(receipt.groupId),
            ByteArrays.withLengthPrefix(receipt.challenge),
            ByteArrays.withLengthPrefix(receipt.memberSigningPublicKey),
            ByteArrays.encodeLong(receipt.receivedAtEpochMilliseconds)
        )

    fun encodeJoinRequest(joinRequest: GroupJoinRequest): ByteArray =
        ByteArrays.concatenate(
            JOIN_REQUEST_DOMAIN,
            ByteArrays.encodeInt(joinRequest.version),
            encodeString(joinRequest.packetId),
            encodeString(joinRequest.invitationId),
            encodeString(joinRequest.groupId),
            encodeProfilePicture(joinRequest.profilePicture),
            ByteArrays.withLengthPrefix(joinRequest.challenge),
            ByteArrays.withLengthPrefix(joinRequest.memberEncryptionPublicKey),
            ByteArrays.withLengthPrefix(joinRequest.memberSigningPublicKey)
        )

    fun encodeInviteDeclined(decline: GroupInviteDecline): ByteArray =
        ByteArrays.concatenate(
            INVITE_DECLINED_DOMAIN,
            ByteArrays.encodeInt(decline.version),
            encodeString(decline.packetId),
            encodeString(decline.invitationId),
            encodeString(decline.groupId),
            ByteArrays.withLengthPrefix(decline.challenge),
            ByteArrays.withLengthPrefix(decline.memberSigningPublicKey)
        )

    fun encodeLeaveRequest(leaveRequest: GroupLeaveRequest): ByteArray =
        ByteArrays.concatenate(
            LEAVE_REQUEST_DOMAIN,
            ByteArrays.encodeInt(leaveRequest.version),
            encodeString(leaveRequest.packetId),
            encodeString(leaveRequest.invitationId),
            encodeString(leaveRequest.groupId),
            ByteArrays.encodeInt(leaveRequest.epoch),
            ByteArrays.withLengthPrefix(leaveRequest.challenge),
            ByteArrays.withLengthPrefix(leaveRequest.memberSigningPublicKey),
            ByteArrays.encodeLong(leaveRequest.requestedAtEpochMilliseconds)
        )

    fun encodeMemberPhoneNumberChanged(phoneNumberChange: GroupMemberPhoneNumberChange): ByteArray =
        ByteArrays.concatenate(
            MEMBER_PHONE_NUMBER_CHANGED_DOMAIN,
            ByteArrays.encodeInt(phoneNumberChange.version),
            encodeString(phoneNumberChange.packetId),
            encodeString(phoneNumberChange.groupId),
            ByteArrays.encodeInt(phoneNumberChange.epoch),
            encodeString(phoneNumberChange.phoneNumber),
            ByteArrays.encodeLong(phoneNumberChange.changedAtEpochMilliseconds),
            ByteArrays.withLengthPrefix(phoneNumberChange.memberSigningPublicKey)
        )

    fun encodeReadyAcknowledgement(acknowledgement: GroupReadyAcknowledgement): ByteArray =
        ByteArrays.concatenate(
            READY_ACKNOWLEDGEMENT_DOMAIN,
            ByteArrays.encodeInt(acknowledgement.version),
            encodeString(acknowledgement.packetId),
            encodeString(acknowledgement.groupId),
            ByteArrays.encodeInt(acknowledgement.epoch),
            encodeString(acknowledgement.welcomePacketId),
            ByteArrays.withLengthPrefix(acknowledgement.keyConfirmation)
        )

    fun encodeMemberActivated(activation: GroupMemberActivation): ByteArray =
        ByteArrays.concatenate(
            MEMBER_ACTIVATED_DOMAIN,
            ByteArrays.encodeInt(activation.version),
            encodeString(activation.packetId),
            encodeString(activation.groupId),
            ByteArrays.encodeInt(activation.epoch),
            encodeString(activation.activationId),
            encodeMembers(listOf(activation.member)),
            ByteArrays.encodeLong(activation.activatedAtEpochMilliseconds),
            ByteArrays.encodeInt(activation.activationRound)
        )

    fun encodeMemberActivationAcknowledgement(acknowledgement: GroupMemberActivationAcknowledgement): ByteArray =
        ByteArrays.concatenate(
            MEMBER_ACTIVATION_ACKNOWLEDGEMENT_DOMAIN,
            ByteArrays.encodeInt(acknowledgement.version),
            encodeString(acknowledgement.packetId),
            encodeString(acknowledgement.groupId),
            ByteArrays.encodeInt(acknowledgement.epoch),
            encodeString(acknowledgement.activationPacketId),
            encodeString(acknowledgement.activationId),
            ByteArrays.encodeInt(acknowledgement.activationRound),
            ByteArrays.withLengthPrefix(acknowledgement.activatedMemberSigningPublicKey),
            ByteArrays.withLengthPrefix(acknowledgement.acknowledgingMemberSigningPublicKey),
            ByteArrays.encodeLong(acknowledgement.acknowledgedAtEpochMilliseconds)
        )

    fun encodeMemberRemoved(removal: GroupMemberRemoval): ByteArray =
        ByteArrays.concatenate(
            if (removal.reason == GroupMemberRemoval.REASON_MEMBER_LEFT) MEMBER_LEFT_DOMAIN else MEMBER_REMOVED_DOMAIN,
            ByteArrays.encodeInt(removal.version),
            encodeString(removal.packetId),
            encodeString(removal.invitationId),
            encodeString(removal.groupId),
            ByteArrays.encodeInt(removal.epoch),
            if (removal.reason == GroupMemberRemoval.REASON_MEMBER_LEFT) encodeString(removal.reason) else byteArrayOf(),
            ByteArrays.withLengthPrefix(removal.challenge),
            ByteArrays.withLengthPrefix(removal.removedMemberSigningPublicKey),
            ByteArrays.encodeLong(removal.removedAtEpochMilliseconds)
        )

    fun encodeMessageAssociatedData(
        version: Int,
        groupId: String,
        epoch: Int,
        messageId: String,
        sentAtEpochMilliseconds: Long,
        profilePicture: ProfilePictureMetadata = ProfilePictureMetadata()
    ): ByteArray =
        ByteArrays.concatenate(
            MESSAGE_ASSOCIATED_DATA_DOMAIN,
            ByteArrays.encodeInt(version),
            encodeString(groupId),
            ByteArrays.encodeInt(epoch),
            encodeString(messageId),
            ByteArrays.encodeLong(sentAtEpochMilliseconds),
            encodeProfilePicture(profilePicture)
        )

    fun encodeMessageSignature(
        associatedData: ByteArray,
        nonce: ByteArray,
        ciphertext: ByteArray
    ): ByteArray =
        ByteArrays.concatenate(
            MESSAGE_SIGNATURE_DOMAIN,
            ByteArrays.withLengthPrefix(associatedData),
            ByteArrays.withLengthPrefix(nonce),
            ByteArrays.withLengthPrefix(ciphertext)
        )

    private fun encodeProfilePicture(metadata: ProfilePictureMetadata): ByteArray =
        ByteArrays.concatenate(
            ByteArrays.encodeLong(metadata.changedAtEpochMilliseconds),
            byteArrayOf(if (metadata.hasPicture) 1 else 0),
            ByteArrays.withLengthPrefix(metadata.payload?.bytes ?: byteArrayOf())
        )

    private fun encodeMembers(members: List<GroupMember>): ByteArray =
        ByteArrays.concatenate(
            ByteArrays.encodeInt(members.size),
            *members.map { member ->
                ByteArrays.concatenate(
                    encodeNullableString(member.displayName),
                    ByteArrays.withLengthPrefix(member.encryptionPublicKey),
                    ByteArrays.withLengthPrefix(member.signingPublicKey),
                    encodeString(member.role),
                    encodeNullableString(member.phoneNumber)
                )
            }.toTypedArray()
        )

    private fun encodeMembershipChange(change: GroupMembershipChange): ByteArray =
        ByteArrays.concatenate(
            byteArrayOf(NON_NULL_VALUE),
            encodeString(change.reason),
            ByteArrays.withLengthPrefix(change.memberSigningPublicKey)
        )

    private fun encodeString(value: String): ByteArray = ByteArrays.withLengthPrefix(value.encodeToByteArray())

    private fun encodeNullableString(value: String?): ByteArray =
        if (value == null) {
            byteArrayOf(NULL_VALUE)
        } else {
            ByteArrays.concatenate(byteArrayOf(NON_NULL_VALUE), encodeString(value))
        }

    private companion object {
        val MEMBER_ACTIVATED_DOMAIN = "sparrow.group-member-activated.v1".encodeToByteArray()
        val MEMBER_ACTIVATION_ACKNOWLEDGEMENT_DOMAIN =
            "sparrow.group-member-activation-acknowledgement.v1".encodeToByteArray()
        val MEMBER_REMOVED_DOMAIN = "sparrow.group-member-removed.v1".encodeToByteArray()
        val MEMBER_LEFT_DOMAIN = "sparrow.group-member-left.v1".encodeToByteArray()
        val CONVERSATION_DELETED_DOMAIN = "sparrow.group-conversation-deleted.v1".encodeToByteArray()
        val LEAVE_REQUEST_DOMAIN = "sparrow.group-leave-request.v1".encodeToByteArray()
        val MEMBER_PHONE_NUMBER_CHANGED_DOMAIN = "sparrow.group-member-phone-number-changed.v1".encodeToByteArray()
        val INVITE_DOMAIN = "sparrow.group-invite.v1".encodeToByteArray()
        val INVITE_RECEIVED_DOMAIN = "sparrow.group-invite-received.v1".encodeToByteArray()
        val JOIN_REQUEST_DOMAIN = "sparrow.group-join-request.v1".encodeToByteArray()
        val INVITE_DECLINED_DOMAIN = "sparrow.group-invite-declined.v1".encodeToByteArray()
        val READY_ACKNOWLEDGEMENT_DOMAIN = "sparrow.group-ready-acknowledgement.v1".encodeToByteArray()
        val WELCOME_DOMAIN = "sparrow.group-welcome.v1".encodeToByteArray()
        val MESSAGE_ASSOCIATED_DATA_DOMAIN = "sparrow.group-message.aad.v1".encodeToByteArray()
        val MESSAGE_SIGNATURE_DOMAIN = "sparrow.group-message.signature.v1".encodeToByteArray()
        const val NULL_VALUE: Byte = 0
        const val NON_NULL_VALUE: Byte = 1
    }
}
