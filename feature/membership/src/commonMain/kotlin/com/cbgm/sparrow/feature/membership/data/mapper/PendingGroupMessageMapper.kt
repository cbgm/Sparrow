package com.cbgm.sparrow.feature.membership.data.mapper

import com.cbgm.sparrow.feature.membership.data.dto.PendingGroupMessageDto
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
import com.cbgm.sparrow.feature.membership.domain.model.OutgoingGroupMessage
import kotlinx.serialization.json.Json

private val pendingGroupMessageJson = Json { classDiscriminator = "messageType" }

internal fun OutgoingGroupMessage.toPendingGroupMessageBytes(): ByteArray =
    pendingGroupMessageJson
        .encodeToString(PendingGroupMessageDto.serializer(), toPendingGroupMessageDto())
        .encodeToByteArray()

internal fun ByteArray.toOutgoingGroupMessage(): OutgoingGroupMessage =
    pendingGroupMessageJson
        .decodeFromString(PendingGroupMessageDto.serializer(), decodeToString())
        .toOutgoingGroupMessage()

private fun OutgoingGroupMessage.toPendingGroupMessageDto(): PendingGroupMessageDto =
    when (this) {
        is GroupInvite ->
            PendingGroupMessageDto.Invite(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                title = title,
                createdAtEpochMilliseconds = createdAtEpochMilliseconds,
                expiresAtEpochMilliseconds = expiresAtEpochMilliseconds,
                profilePicture = profilePicture,
                challenge = challenge,
                ownerEncryptionPublicKey = ownerEncryptionPublicKey,
                ownerSigningPublicKey = ownerSigningPublicKey,
                ownerSignature = ownerSignature
            )
        is GroupInviteReceipt ->
            PendingGroupMessageDto.InviteReceipt(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                challenge = challenge,
                memberSigningPublicKey = memberSigningPublicKey,
                receivedAtEpochMilliseconds = receivedAtEpochMilliseconds,
                memberSignature = memberSignature
            )
        is GroupJoinRequest ->
            PendingGroupMessageDto.JoinRequest(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                profilePicture = profilePicture,
                challenge = challenge,
                memberEncryptionPublicKey = memberEncryptionPublicKey,
                memberSigningPublicKey = memberSigningPublicKey,
                memberSignature = memberSignature
            )
        is GroupInviteDecline ->
            PendingGroupMessageDto.InviteDecline(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                challenge = challenge,
                memberSigningPublicKey = memberSigningPublicKey,
                memberSignature = memberSignature
            )
        is GroupWelcome ->
            PendingGroupMessageDto.Welcome(
                packetId = packetId,
                version = version,
                groupId = groupId,
                title = title,
                createdAtEpochMilliseconds = createdAtEpochMilliseconds,
                epoch = epoch,
                members = members.map { member -> member.toMemberDto() },
                wrappedGroupKey = wrappedGroupKey,
                ownerSignature = ownerSignature,
                membershipChange =
                    membershipChange?.let { change ->
                        PendingGroupMessageDto.MembershipChange(change.reason, change.memberSigningPublicKey)
                    }
            )
        is GroupMemberActivation ->
            PendingGroupMessageDto.MemberActivation(
                packetId = packetId,
                version = version,
                groupId = groupId,
                epoch = epoch,
                activationId = activationId,
                member = member.toMemberDto(),
                activatedAtEpochMilliseconds = activatedAtEpochMilliseconds,
                activationRound = activationRound,
                ownerSignature = ownerSignature
            )
        is GroupMemberActivationAcknowledgement ->
            PendingGroupMessageDto.MemberActivationAcknowledgement(
                packetId = packetId,
                version = version,
                groupId = groupId,
                epoch = epoch,
                activationPacketId = activationPacketId,
                activationId = activationId,
                activationRound = activationRound,
                activatedMemberSigningPublicKey = activatedMemberSigningPublicKey,
                acknowledgingMemberSigningPublicKey = acknowledgingMemberSigningPublicKey,
                acknowledgedAtEpochMilliseconds = acknowledgedAtEpochMilliseconds,
                memberSignature = memberSignature
            )
        is GroupReadyAcknowledgement ->
            PendingGroupMessageDto.ReadyAcknowledgement(
                packetId = packetId,
                version = version,
                groupId = groupId,
                epoch = epoch,
                welcomePacketId = welcomePacketId,
                keyConfirmation = keyConfirmation,
                memberSignature = memberSignature
            )
        is GroupLeaveRequest ->
            PendingGroupMessageDto.LeaveRequest(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                epoch = epoch,
                challenge = challenge,
                memberSigningPublicKey = memberSigningPublicKey,
                requestedAtEpochMilliseconds = requestedAtEpochMilliseconds,
                memberSignature = memberSignature
            )
        is GroupMemberRemoval ->
            PendingGroupMessageDto.MemberRemoval(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                epoch = epoch,
                reason = reason,
                challenge = challenge,
                removedMemberSigningPublicKey = removedMemberSigningPublicKey,
                removedAtEpochMilliseconds = removedAtEpochMilliseconds,
                ownerSignature = ownerSignature
            )
        is GroupMemberPhoneNumberChange ->
            PendingGroupMessageDto.MemberPhoneNumberChange(
                packetId = packetId,
                version = version,
                groupId = groupId,
                epoch = epoch,
                phoneNumber = phoneNumber,
                changedAtEpochMilliseconds = changedAtEpochMilliseconds,
                memberSigningPublicKey = memberSigningPublicKey,
                memberSignature = memberSignature
            )
        is GroupConversationDeletion ->
            PendingGroupMessageDto.ConversationDeletion(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                epoch = epoch,
                challenge = challenge,
                deletedAtEpochMilliseconds = deletedAtEpochMilliseconds,
                ownerSignature = ownerSignature
            )
    }

private fun PendingGroupMessageDto.toOutgoingGroupMessage(): OutgoingGroupMessage =
    when (this) {
        is PendingGroupMessageDto.Invite ->
            GroupInvite(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                title = title,
                createdAtEpochMilliseconds = createdAtEpochMilliseconds,
                expiresAtEpochMilliseconds = expiresAtEpochMilliseconds,
                profilePicture = profilePicture,
                challenge = challenge,
                ownerEncryptionPublicKey = ownerEncryptionPublicKey,
                ownerSigningPublicKey = ownerSigningPublicKey,
                ownerSignature = ownerSignature
            )
        is PendingGroupMessageDto.InviteReceipt ->
            GroupInviteReceipt(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                challenge = challenge,
                memberSigningPublicKey = memberSigningPublicKey,
                receivedAtEpochMilliseconds = receivedAtEpochMilliseconds,
                memberSignature = memberSignature
            )
        is PendingGroupMessageDto.JoinRequest ->
            GroupJoinRequest(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                profilePicture = profilePicture,
                challenge = challenge,
                memberEncryptionPublicKey = memberEncryptionPublicKey,
                memberSigningPublicKey = memberSigningPublicKey,
                memberSignature = memberSignature
            )
        is PendingGroupMessageDto.InviteDecline ->
            GroupInviteDecline(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                challenge = challenge,
                memberSigningPublicKey = memberSigningPublicKey,
                memberSignature = memberSignature
            )
        is PendingGroupMessageDto.Welcome ->
            GroupWelcome(
                packetId = packetId,
                version = version,
                groupId = groupId,
                title = title,
                createdAtEpochMilliseconds = createdAtEpochMilliseconds,
                epoch = epoch,
                members = members.map { member -> member.toGroupMember() },
                wrappedGroupKey = wrappedGroupKey,
                ownerSignature = ownerSignature,
                membershipChange =
                    membershipChange?.let { change -> GroupMembershipChange(change.reason, change.memberSigningPublicKey) }
            )
        is PendingGroupMessageDto.MemberActivation ->
            GroupMemberActivation(
                packetId = packetId,
                version = version,
                groupId = groupId,
                epoch = epoch,
                activationId = activationId,
                member = member.toGroupMember(),
                activatedAtEpochMilliseconds = activatedAtEpochMilliseconds,
                activationRound = activationRound,
                ownerSignature = ownerSignature
            )
        is PendingGroupMessageDto.MemberActivationAcknowledgement ->
            GroupMemberActivationAcknowledgement(
                packetId = packetId,
                version = version,
                groupId = groupId,
                epoch = epoch,
                activationPacketId = activationPacketId,
                activationId = activationId,
                activationRound = activationRound,
                activatedMemberSigningPublicKey = activatedMemberSigningPublicKey,
                acknowledgingMemberSigningPublicKey = acknowledgingMemberSigningPublicKey,
                acknowledgedAtEpochMilliseconds = acknowledgedAtEpochMilliseconds,
                memberSignature = memberSignature
            )
        is PendingGroupMessageDto.ReadyAcknowledgement ->
            GroupReadyAcknowledgement(
                packetId = packetId,
                version = version,
                groupId = groupId,
                epoch = epoch,
                welcomePacketId = welcomePacketId,
                keyConfirmation = keyConfirmation,
                memberSignature = memberSignature
            )
        is PendingGroupMessageDto.LeaveRequest ->
            GroupLeaveRequest(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                epoch = epoch,
                challenge = challenge,
                memberSigningPublicKey = memberSigningPublicKey,
                requestedAtEpochMilliseconds = requestedAtEpochMilliseconds,
                memberSignature = memberSignature
            )
        is PendingGroupMessageDto.MemberRemoval ->
            GroupMemberRemoval(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                epoch = epoch,
                reason = reason,
                challenge = challenge,
                removedMemberSigningPublicKey = removedMemberSigningPublicKey,
                removedAtEpochMilliseconds = removedAtEpochMilliseconds,
                ownerSignature = ownerSignature
            )
        is PendingGroupMessageDto.MemberPhoneNumberChange ->
            GroupMemberPhoneNumberChange(
                packetId = packetId,
                version = version,
                groupId = groupId,
                epoch = epoch,
                phoneNumber = phoneNumber,
                changedAtEpochMilliseconds = changedAtEpochMilliseconds,
                memberSigningPublicKey = memberSigningPublicKey,
                memberSignature = memberSignature
            )
        is PendingGroupMessageDto.ConversationDeletion ->
            GroupConversationDeletion(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                epoch = epoch,
                challenge = challenge,
                deletedAtEpochMilliseconds = deletedAtEpochMilliseconds,
                ownerSignature = ownerSignature
            )
    }

private fun GroupMember.toMemberDto(): PendingGroupMessageDto.Member =
    PendingGroupMessageDto.Member(displayName, encryptionPublicKey, signingPublicKey, role, phoneNumber)

private fun PendingGroupMessageDto.Member.toGroupMember(): GroupMember =
    GroupMember(displayName, encryptionPublicKey, signingPublicKey, role, phoneNumber)
