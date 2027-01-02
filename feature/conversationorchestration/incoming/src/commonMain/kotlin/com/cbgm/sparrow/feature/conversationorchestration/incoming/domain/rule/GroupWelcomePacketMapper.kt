package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.rule

import com.cbgm.sparrow.core.packet.GroupCreatedPacket
import com.cbgm.sparrow.core.packet.GroupMemberActivatedPacket
import com.cbgm.sparrow.core.packet.GroupMemberActivationAcknowledgementPacket
import com.cbgm.sparrow.core.packet.GroupMemberPayload
import com.cbgm.sparrow.core.packet.GroupReadyAcknowledgementPacket
import com.cbgm.sparrow.feature.membership.domain.model.GroupMember
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberActivation
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberActivationAcknowledgement
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipChange
import com.cbgm.sparrow.feature.membership.domain.model.GroupReadyAcknowledgement
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome

internal fun GroupCreatedPacket.toGroupWelcome(): GroupWelcome =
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

internal fun GroupMemberActivatedPacket.toGroupMemberActivation(): GroupMemberActivation =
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

internal fun GroupMemberActivationAcknowledgementPacket.toGroupMemberActivationAcknowledgement(): GroupMemberActivationAcknowledgement =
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

internal fun GroupReadyAcknowledgementPacket.toGroupReadyAcknowledgement(): GroupReadyAcknowledgement =
    GroupReadyAcknowledgement(
        packetId = packetId,
        version = version,
        groupId = groupId,
        epoch = epoch,
        welcomePacketId = welcomePacketId,
        keyConfirmation = keyConfirmation,
        memberSignature = memberSignature
    )

private fun GroupMemberPayload.toGroupMember(): GroupMember =
    GroupMember(displayName, encryptionPublicKey, signingPublicKey, role, phoneNumber)
