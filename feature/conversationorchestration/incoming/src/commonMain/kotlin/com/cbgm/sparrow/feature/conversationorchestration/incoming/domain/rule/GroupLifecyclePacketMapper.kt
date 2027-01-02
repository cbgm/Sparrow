package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.rule

import com.cbgm.sparrow.core.packet.GroupConversationDeletedPacket
import com.cbgm.sparrow.core.packet.GroupLeaveRequestPacket
import com.cbgm.sparrow.core.packet.GroupMemberPhoneNumberChangedPacket
import com.cbgm.sparrow.core.packet.GroupMemberRemovedPacket
import com.cbgm.sparrow.feature.membership.domain.model.GroupConversationDeletion
import com.cbgm.sparrow.feature.membership.domain.model.GroupLeaveRequest
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPhoneNumberChange
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemoval

internal fun GroupLeaveRequestPacket.toGroupLeaveRequest(): GroupLeaveRequest =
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

internal fun GroupMemberRemovedPacket.toGroupMemberRemoval(): GroupMemberRemoval =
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

internal fun GroupMemberPhoneNumberChangedPacket.toGroupMemberPhoneNumberChange(): GroupMemberPhoneNumberChange =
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

internal fun GroupConversationDeletedPacket.toGroupConversationDeletion(): GroupConversationDeletion =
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
