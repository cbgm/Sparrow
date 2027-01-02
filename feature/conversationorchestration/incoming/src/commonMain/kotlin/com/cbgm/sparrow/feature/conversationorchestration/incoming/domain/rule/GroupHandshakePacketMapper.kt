package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.rule

import com.cbgm.sparrow.core.packet.GroupInviteDeclinedPacket
import com.cbgm.sparrow.core.packet.GroupInvitePacket
import com.cbgm.sparrow.core.packet.GroupInviteReceivedPacket
import com.cbgm.sparrow.core.packet.GroupJoinRequestPacket
import com.cbgm.sparrow.feature.membership.domain.model.GroupInvite
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteDecline
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteReceipt
import com.cbgm.sparrow.feature.membership.domain.model.GroupJoinRequest

internal fun GroupInvitePacket.toGroupInvite(): GroupInvite =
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

internal fun GroupInviteReceivedPacket.toGroupInviteReceipt(): GroupInviteReceipt =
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

internal fun GroupJoinRequestPacket.toGroupJoinRequest(): GroupJoinRequest =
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

internal fun GroupInviteDeclinedPacket.toGroupInviteDecline(): GroupInviteDecline =
    GroupInviteDecline(
        packetId = packetId,
        version = version,
        invitationId = invitationId,
        groupId = groupId,
        challenge = challenge,
        memberSigningPublicKey = memberSigningPublicKey,
        memberSignature = memberSignature
    )
