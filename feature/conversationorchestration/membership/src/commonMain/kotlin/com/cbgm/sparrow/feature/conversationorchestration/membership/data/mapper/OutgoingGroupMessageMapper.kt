package com.cbgm.sparrow.feature.conversationorchestration.membership.data.mapper

import com.cbgm.sparrow.core.packet.GroupInviteDeclinedPacket
import com.cbgm.sparrow.core.packet.GroupInvitePacket
import com.cbgm.sparrow.core.packet.GroupInviteReceivedPacket
import com.cbgm.sparrow.core.packet.GroupJoinRequestPacket
import com.cbgm.sparrow.core.packet.SparrowPacket
import com.cbgm.sparrow.feature.membership.domain.model.GroupInvite
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteDecline
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteReceipt
import com.cbgm.sparrow.feature.membership.domain.model.GroupJoinRequest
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
    }
