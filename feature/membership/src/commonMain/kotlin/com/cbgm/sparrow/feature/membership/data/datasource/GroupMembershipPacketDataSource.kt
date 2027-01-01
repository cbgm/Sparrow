package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.domain.model.LocalPublicIdentity
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipPayloadMapper
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcomePacketIds
import com.cbgm.sparrow.protocol.packet.GroupConversationDeletedPacket
import com.cbgm.sparrow.protocol.packet.GroupInviteDeclinedPacket
import com.cbgm.sparrow.protocol.packet.GroupInvitePacket
import com.cbgm.sparrow.protocol.packet.GroupInviteReceivedPacket
import com.cbgm.sparrow.protocol.packet.GroupJoinRequestPacket
import com.cbgm.sparrow.protocol.packet.GroupLeaveRequestPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivatedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivationAcknowledgementPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberPayload
import com.cbgm.sparrow.protocol.packet.GroupMemberPhoneNumberChangedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberRemovedPacket
import com.cbgm.sparrow.protocol.packet.GroupReadyAcknowledgementPacket
import com.cbgm.sparrow.protocol.profile.ProfilePictureMetadata

internal class GroupMembershipPacketDataSource(
    private val groupCryptoDataSource: GroupCryptoDataSource,
    private val groupMembershipPayloadMapper: GroupMembershipPayloadMapper
) {
    fun welcomePacketId(groupId: String, invitationId: String, epoch: Int): String =
        GroupWelcomePacketIds.of(groupId, invitationId, epoch)

    suspend fun verifyConversationDeleted(
        packet: GroupConversationDeletedPacket,
        expectedOwnerSigningPublicKey: ByteArray
    ): Result<Unit> =
        groupCryptoDataSource.verify(
            payload = groupMembershipPayloadMapper.encodeConversationDeleted(packet),
            signature = packet.ownerSignature,
            signingPublicKey = expectedOwnerSigningPublicKey
        )

    suspend fun createConversationDeleted(
        invitationId: String,
        groupId: String,
        epoch: Int,
        challenge: ByteArray,
        deletedAtEpochMilliseconds: Long,
        ownerSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupConversationDeletedPacket> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupConversationDeletedPacket(
                    packetId = "group-conversation-deleted-$invitationId",
                    invitationId = invitationId,
                    groupId = groupId,
                    epoch = epoch,
                    challenge = challenge.copyOf(),
                    deletedAtEpochMilliseconds = deletedAtEpochMilliseconds,
                    ownerSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCryptoDataSource
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeConversationDeleted(unsignedPacket),
                        signingPrivateKey = ownerSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(ownerSignature = signature)
        }

    suspend fun createInvite(
        invitationId: String,
        groupId: String,
        title: String,
        createdAtEpochMilliseconds: Long,
        expiresAtEpochMilliseconds: Long,
        ownerIdentity: LocalPublicIdentity,
        ownerSigningKeyPair: LocalSigningKeyPair,
        profilePicture: ProfilePictureMetadata = ProfilePictureMetadata()
    ): Result<GroupInvitePacket> =
        safeSuspendCall(logFailure = false) {
            check(ownerIdentity.signingPublicKey.contentEquals(ownerSigningKeyPair.publicKey)) {
                "Owner signing identity does not match the local signing key"
            }

            val unsignedPacket =
                GroupInvitePacket(
                    packetId = invitePacketId(invitationId),
                    invitationId = invitationId,
                    groupId = groupId,
                    title = title,
                    createdAtEpochMilliseconds = createdAtEpochMilliseconds,
                    expiresAtEpochMilliseconds = expiresAtEpochMilliseconds,
                    profilePicture = profilePicture,
                    challenge = groupCryptoDataSource.generateInvitationChallenge().getOrThrow(),
                    ownerEncryptionPublicKey = ownerIdentity.encryptionPublicKey.copyOf(),
                    ownerSigningPublicKey = ownerIdentity.signingPublicKey.copyOf(),
                    ownerSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCryptoDataSource
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeInvite(unsignedPacket),
                        signingPrivateKey = ownerSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(ownerSignature = signature)
        }

    suspend fun verifyInvite(packet: GroupInvitePacket): Result<Unit> =
        groupCryptoDataSource.verify(
            payload = groupMembershipPayloadMapper.encodeInvite(packet),
            signature = packet.ownerSignature,
            signingPublicKey = packet.ownerSigningPublicKey
        )

    suspend fun createInviteReceived(
        invite: GroupInvitePacket,
        receivedAtEpochMilliseconds: Long,
        memberSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupInviteReceivedPacket> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupInviteReceivedPacket(
                    packetId = inviteReceivedPacketId(invite.invitationId),
                    invitationId = invite.invitationId,
                    groupId = invite.groupId,
                    challenge = invite.challenge.copyOf(),
                    memberSigningPublicKey = memberSigningKeyPair.publicKey.copyOf(),
                    receivedAtEpochMilliseconds = receivedAtEpochMilliseconds,
                    memberSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCryptoDataSource
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeInviteReceived(unsignedPacket),
                        signingPrivateKey = memberSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(memberSignature = signature)
        }

    suspend fun verifyInviteReceived(packet: GroupInviteReceivedPacket): Result<Unit> =
        groupCryptoDataSource.verify(
            payload = groupMembershipPayloadMapper.encodeInviteReceived(packet),
            signature = packet.memberSignature,
            signingPublicKey = packet.memberSigningPublicKey
        )

    suspend fun createJoinRequest(
        invitationId: String,
        groupId: String,
        challenge: ByteArray,
        memberIdentity: LocalPublicIdentity,
        memberSigningKeyPair: LocalSigningKeyPair,
        profilePicture: ProfilePictureMetadata = ProfilePictureMetadata()
    ): Result<GroupJoinRequestPacket> =
        safeSuspendCall(logFailure = false) {
            check(memberIdentity.signingPublicKey.contentEquals(memberSigningKeyPair.publicKey)) {
                "Member signing identity does not match the local signing key"
            }

            val unsignedPacket =
                GroupJoinRequestPacket(
                    packetId = joinRequestPacketId(invitationId),
                    invitationId = invitationId,
                    groupId = groupId,
                    profilePicture = profilePicture,
                    challenge = challenge.copyOf(),
                    memberEncryptionPublicKey = memberIdentity.encryptionPublicKey.copyOf(),
                    memberSigningPublicKey = memberIdentity.signingPublicKey.copyOf(),
                    memberSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCryptoDataSource
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeJoinRequest(unsignedPacket),
                        signingPrivateKey = memberSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(memberSignature = signature)
        }

    suspend fun verifyJoinRequest(packet: GroupJoinRequestPacket): Result<Unit> =
        groupCryptoDataSource.verify(
            payload = groupMembershipPayloadMapper.encodeJoinRequest(packet),
            signature = packet.memberSignature,
            signingPublicKey = packet.memberSigningPublicKey
        )

    suspend fun createDecline(
        invitationId: String,
        groupId: String,
        challenge: ByteArray,
        memberSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupInviteDeclinedPacket> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupInviteDeclinedPacket(
                    packetId = declinePacketId(invitationId),
                    invitationId = invitationId,
                    groupId = groupId,
                    challenge = challenge.copyOf(),
                    memberSigningPublicKey = memberSigningKeyPair.publicKey.copyOf(),
                    memberSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCryptoDataSource
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeInviteDeclined(unsignedPacket),
                        signingPrivateKey = memberSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(memberSignature = signature)
        }

    suspend fun verifyDecline(packet: GroupInviteDeclinedPacket): Result<Unit> =
        groupCryptoDataSource.verify(
            payload = groupMembershipPayloadMapper.encodeInviteDeclined(packet),
            signature = packet.memberSignature,
            signingPublicKey = packet.memberSigningPublicKey
        )

    suspend fun createLeaveRequest(
        invitationId: String,
        groupId: String,
        epoch: Int,
        challenge: ByteArray,
        requestedAtEpochMilliseconds: Long,
        memberSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupLeaveRequestPacket> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupLeaveRequestPacket(
                    packetId = leaveRequestPacketId(invitationId, epoch),
                    invitationId = invitationId,
                    groupId = groupId,
                    epoch = epoch,
                    challenge = challenge.copyOf(),
                    memberSigningPublicKey = memberSigningKeyPair.publicKey.copyOf(),
                    requestedAtEpochMilliseconds = requestedAtEpochMilliseconds,
                    memberSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCryptoDataSource
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeLeaveRequest(unsignedPacket),
                        signingPrivateKey = memberSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(memberSignature = signature)
        }

    suspend fun verifyLeaveRequest(
        packet: GroupLeaveRequestPacket,
        expectedMemberSigningPublicKey: ByteArray
    ): Result<Unit> =
        groupCryptoDataSource.verify(
            payload = groupMembershipPayloadMapper.encodeLeaveRequest(packet),
            signature = packet.memberSignature,
            signingPublicKey = expectedMemberSigningPublicKey
        )

    suspend fun createMemberPhoneNumberChanged(
        groupId: String,
        epoch: Int,
        phoneNumber: String,
        changedAtEpochMilliseconds: Long,
        adminContactId: String,
        memberSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupMemberPhoneNumberChangedPacket> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupMemberPhoneNumberChangedPacket(
                    // One packet per change, group and admin: a repeated announcement queues nothing twice.
                    packetId = "group-member-phone-number-$groupId-$changedAtEpochMilliseconds-$adminContactId",
                    groupId = groupId,
                    epoch = epoch,
                    phoneNumber = phoneNumber,
                    changedAtEpochMilliseconds = changedAtEpochMilliseconds,
                    memberSigningPublicKey = memberSigningKeyPair.publicKey.copyOf(),
                    memberSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCryptoDataSource
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeMemberPhoneNumberChanged(unsignedPacket),
                        signingPrivateKey = memberSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(memberSignature = signature)
        }

    suspend fun verifyMemberPhoneNumberChanged(
        packet: GroupMemberPhoneNumberChangedPacket,
        expectedMemberSigningPublicKey: ByteArray
    ): Result<Unit> =
        groupCryptoDataSource.verify(
            payload = groupMembershipPayloadMapper.encodeMemberPhoneNumberChanged(packet),
            signature = packet.memberSignature,
            signingPublicKey = expectedMemberSigningPublicKey
        )

    suspend fun createReadyAcknowledgement(
        groupId: String,
        epoch: Int,
        welcomePacketId: String,
        keyConfirmation: ByteArray,
        memberSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupReadyAcknowledgementPacket> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupReadyAcknowledgementPacket(
                    packetId = "group-ready-$groupId-$epoch-$welcomePacketId",
                    groupId = groupId,
                    epoch = epoch,
                    welcomePacketId = welcomePacketId,
                    keyConfirmation = keyConfirmation.copyOf(),
                    memberSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCryptoDataSource.sign(
                    payload = groupMembershipPayloadMapper.encodeReadyAcknowledgement(unsignedPacket),
                    signingPrivateKey = memberSigningKeyPair.privateKey
                ).getOrThrow()
            unsignedPacket.copy(memberSignature = signature)
        }

    suspend fun verifyReadyAcknowledgement(
        packet: GroupReadyAcknowledgementPacket,
        expectedMemberSigningPublicKey: ByteArray
    ): Result<Unit> =
        groupCryptoDataSource.verify(
            payload = groupMembershipPayloadMapper.encodeReadyAcknowledgement(packet),
            signature = packet.memberSignature,
            signingPublicKey = expectedMemberSigningPublicKey
        )

    suspend fun createMemberActivated(
        groupId: String,
        epoch: Int,
        member: GroupMemberPayload,
        activatedAtEpochMilliseconds: Long,
        activationRound: Int,
        activationId: String,
        memberReferenceId: String,
        recipientContactId: String,
        ownerSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupMemberActivatedPacket> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupMemberActivatedPacket(
                    packetId =
                        memberActivatedPacketId(
                            groupId = groupId,
                            epoch = epoch,
                            activationId = activationId,
                            activationRound = activationRound,
                            memberReferenceId = memberReferenceId,
                            recipientContactId = recipientContactId
                        ),
                    groupId = groupId,
                    epoch = epoch,
                    activationId = activationId,
                    member = member,
                    activatedAtEpochMilliseconds = activatedAtEpochMilliseconds,
                    activationRound = activationRound,
                    ownerSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCryptoDataSource
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeMemberActivated(unsignedPacket),
                        signingPrivateKey = ownerSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(ownerSignature = signature)
        }

    suspend fun verifyMemberActivated(
        packet: GroupMemberActivatedPacket,
        expectedOwnerSigningPublicKey: ByteArray
    ): Result<Unit> =
        groupCryptoDataSource.verify(
            payload = groupMembershipPayloadMapper.encodeMemberActivated(packet),
            signature = packet.ownerSignature,
            signingPublicKey = expectedOwnerSigningPublicKey
        )

    suspend fun createMemberActivationAcknowledgement(
        activationPacket: GroupMemberActivatedPacket,
        acknowledgedAtEpochMilliseconds: Long,
        memberSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupMemberActivationAcknowledgementPacket> = safeSuspendCall(logFailure = false) {
        val unsigned = GroupMemberActivationAcknowledgementPacket(
            packetId = "group-member-activation-acknowledgement-${activationPacket.packetId}",
            groupId = activationPacket.groupId,
            epoch = activationPacket.epoch,
            activationPacketId = activationPacket.packetId,
            activationId = activationPacket.activationId,
            activationRound = activationPacket.activationRound,
            activatedMemberSigningPublicKey = activationPacket.member.signingPublicKey.copyOf(),
            acknowledgingMemberSigningPublicKey = memberSigningKeyPair.publicKey.copyOf(),
            acknowledgedAtEpochMilliseconds = acknowledgedAtEpochMilliseconds,
            memberSignature = UNSIGNED_PACKET_MARKER
        )
        val signature = groupCryptoDataSource.sign(
            payload = groupMembershipPayloadMapper.encodeMemberActivationAcknowledgement(unsigned),
            signingPrivateKey = memberSigningKeyPair.privateKey
        ).getOrThrow()
        unsigned.copy(memberSignature = signature)
    }

    suspend fun verifyMemberActivationAcknowledgement(
        packet: GroupMemberActivationAcknowledgementPacket,
        expectedMemberSigningPublicKey: ByteArray
    ): Result<Unit> =
        groupCryptoDataSource.verify(
            payload = groupMembershipPayloadMapper.encodeMemberActivationAcknowledgement(packet),
            signature = packet.memberSignature,
            signingPublicKey = expectedMemberSigningPublicKey
        )

    suspend fun verifyMemberRemoved(
        packet: GroupMemberRemovedPacket,
        expectedOwnerSigningPublicKey: ByteArray
    ): Result<Unit> =
        groupCryptoDataSource.verify(
            payload = groupMembershipPayloadMapper.encodeMemberRemoved(packet),
            signature = packet.ownerSignature,
            signingPublicKey = expectedOwnerSigningPublicKey
        )

    suspend fun createMemberRemoved(
        invitationId: String,
        groupId: String,
        epoch: Int,
        reason: String,
        challenge: ByteArray,
        removedMemberSigningPublicKey: ByteArray,
        removedAtEpochMilliseconds: Long,
        ownerSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupMemberRemovedPacket> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupMemberRemovedPacket(
                    packetId = memberRemovedPacketId(invitationId, epoch),
                    invitationId = invitationId,
                    groupId = groupId,
                    epoch = epoch,
                    reason = reason,
                    challenge = challenge.copyOf(),
                    removedMemberSigningPublicKey = removedMemberSigningPublicKey.copyOf(),
                    removedAtEpochMilliseconds = removedAtEpochMilliseconds,
                    ownerSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCryptoDataSource
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeMemberRemoved(unsignedPacket),
                        signingPrivateKey = ownerSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(ownerSignature = signature)
        }

    fun memberActivatedPacketId(
        groupId: String,
        epoch: Int,
        activationId: String,
        activationRound: Int,
        memberReferenceId: String,
        recipientContactId: String
    ): String = "group-member-activated-$groupId-$epoch-$activationId-$activationRound-$memberReferenceId-$recipientContactId"

    private fun memberRemovedPacketId(
        invitationId: String,
        epoch: Int
    ): String = "group-member-removed-$invitationId-$epoch"

    private fun invitePacketId(invitationId: String): String = "group-invite-$invitationId"

    private fun joinRequestPacketId(invitationId: String): String = "group-join-$invitationId"

    private fun declinePacketId(invitationId: String): String = "group-decline-$invitationId"

    private fun leaveRequestPacketId(
        invitationId: String,
        epoch: Int
    ): String = "group-leave-$invitationId-$epoch"

    private fun inviteReceivedPacketId(invitationId: String): String =
        "group-invite-received-$invitationId"

    private companion object {
        val UNSIGNED_PACKET_MARKER = byteArrayOf(0)
    }
}
