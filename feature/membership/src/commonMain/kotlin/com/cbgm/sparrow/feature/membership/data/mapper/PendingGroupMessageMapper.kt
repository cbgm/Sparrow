package com.cbgm.sparrow.feature.membership.data.mapper

import com.cbgm.sparrow.feature.membership.data.dto.PendingGroupMessageDto
import com.cbgm.sparrow.feature.membership.domain.model.GroupInvite
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteDecline
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteReceipt
import com.cbgm.sparrow.feature.membership.domain.model.GroupJoinRequest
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
    }
