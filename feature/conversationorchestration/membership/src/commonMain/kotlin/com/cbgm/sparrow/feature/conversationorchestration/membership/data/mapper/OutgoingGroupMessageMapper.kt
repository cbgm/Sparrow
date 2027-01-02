package com.cbgm.sparrow.feature.conversationorchestration.membership.data.mapper

import com.cbgm.sparrow.core.packet.GroupConversationDeletedPacket
import com.cbgm.sparrow.core.packet.GroupCreatedPacket
import com.cbgm.sparrow.core.packet.GroupInviteDeclinedPacket
import com.cbgm.sparrow.core.packet.GroupInvitePacket
import com.cbgm.sparrow.core.packet.GroupInviteReceivedPacket
import com.cbgm.sparrow.core.packet.GroupJoinRequestPacket
import com.cbgm.sparrow.core.packet.GroupLeaveRequestPacket
import com.cbgm.sparrow.core.packet.GroupMemberActivatedPacket
import com.cbgm.sparrow.core.packet.GroupMemberActivationAcknowledgementPacket
import com.cbgm.sparrow.core.packet.GroupMemberPayload
import com.cbgm.sparrow.core.packet.GroupMemberPhoneNumberChangedPacket
import com.cbgm.sparrow.core.packet.GroupMemberRemovedPacket
import com.cbgm.sparrow.core.packet.GroupMembershipChangePayload
import com.cbgm.sparrow.core.packet.GroupReadyAcknowledgementPacket
import com.cbgm.sparrow.core.packet.SparrowPacket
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
import com.cbgm.sparrow.feature.membership.domain.model.GroupReadyAcknowledgement
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome
import com.cbgm.sparrow.feature.membership.domain.model.OutgoingGroupMessage

internal fun OutgoingGroupMessage.toPacket(): SparrowPacket =
    when (this) {
        is GroupInvite ->
            GroupInvitePacket(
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
            GroupInviteReceivedPacket(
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
            GroupJoinRequestPacket(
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
            GroupInviteDeclinedPacket(
                packetId = packetId,
                version = version,
                invitationId = invitationId,
                groupId = groupId,
                challenge = challenge,
                memberSigningPublicKey = memberSigningPublicKey,
                memberSignature = memberSignature
            )
        is GroupWelcome ->
            GroupCreatedPacket(
                packetId = packetId,
                version = version,
                groupId = groupId,
                title = title,
                createdAtEpochMilliseconds = createdAtEpochMilliseconds,
                epoch = epoch,
                members = members.map { member -> member.toGroupMemberPayload() },
                wrappedGroupKey = wrappedGroupKey,
                ownerSignature = ownerSignature,
                membershipChange =
                    membershipChange?.let { change ->
                        GroupMembershipChangePayload(change.reason, change.memberSigningPublicKey)
                    }
            )
        is GroupMemberActivation ->
            GroupMemberActivatedPacket(
                packetId = packetId,
                version = version,
                groupId = groupId,
                epoch = epoch,
                activationId = activationId,
                member = member.toGroupMemberPayload(),
                activatedAtEpochMilliseconds = activatedAtEpochMilliseconds,
                activationRound = activationRound,
                ownerSignature = ownerSignature
            )
        is GroupMemberActivationAcknowledgement ->
            GroupMemberActivationAcknowledgementPacket(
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
            GroupReadyAcknowledgementPacket(
                packetId = packetId,
                version = version,
                groupId = groupId,
                epoch = epoch,
                welcomePacketId = welcomePacketId,
                keyConfirmation = keyConfirmation,
                memberSignature = memberSignature
            )
        is GroupLeaveRequest ->
            GroupLeaveRequestPacket(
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
            GroupMemberRemovedPacket(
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
            GroupMemberPhoneNumberChangedPacket(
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
            GroupConversationDeletedPacket(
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

private fun GroupMember.toGroupMemberPayload(): GroupMemberPayload =
    GroupMemberPayload(displayName, encryptionPublicKey, signingPublicKey, role, phoneNumber)
