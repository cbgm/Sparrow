package com.cbgm.sparrow.feature.membership.data.datasource
import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.packet.ProtocolVersion
import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.domain.model.LocalPublicIdentity
import com.cbgm.sparrow.feature.membership.data.engine.GroupCrypto
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipPayloadMapper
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
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcomePacketIds

internal class GroupMembershipPacketDataSource(
    private val groupCrypto: GroupCrypto,
    private val groupMembershipPayloadMapper: GroupMembershipPayloadMapper
) {
    fun welcomePacketId(groupId: String, invitationId: String, epoch: Int): String =
        GroupWelcomePacketIds.of(groupId, invitationId, epoch)

    suspend fun verifyConversationDeleted(
        deletion: GroupConversationDeletion,
        expectedOwnerSigningPublicKey: ByteArray
    ): Result<Unit> =
        groupCrypto.verify(
            payload = groupMembershipPayloadMapper.encodeConversationDeleted(deletion),
            signature = deletion.ownerSignature,
            signingPublicKey = expectedOwnerSigningPublicKey
        )

    suspend fun createConversationDeleted(
        invitationId: String,
        groupId: String,
        epoch: Int,
        challenge: ByteArray,
        deletedAtEpochMilliseconds: Long,
        ownerSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupConversationDeletion> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupConversationDeletion(
                    packetId = "group-conversation-deleted-$invitationId",
                    invitationId = invitationId,
                    groupId = groupId,
                    epoch = epoch,
                    challenge = challenge.copyOf(),
                    deletedAtEpochMilliseconds = deletedAtEpochMilliseconds,
                    ownerSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCrypto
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
    ): Result<GroupInvite> =
        safeSuspendCall(logFailure = false) {
            check(ownerIdentity.signingPublicKey.contentEquals(ownerSigningKeyPair.publicKey)) {
                "Owner signing identity does not match the local signing key"
            }

            val unsignedPacket =
                GroupInvite(
                    packetId = invitePacketId(invitationId),
                    version = ProtocolVersion.CURRENT,
                    invitationId = invitationId,
                    groupId = groupId,
                    title = title,
                    createdAtEpochMilliseconds = createdAtEpochMilliseconds,
                    expiresAtEpochMilliseconds = expiresAtEpochMilliseconds,
                    profilePicture = profilePicture,
                    challenge = groupCrypto.generateInvitationChallenge().getOrThrow(),
                    ownerEncryptionPublicKey = ownerIdentity.encryptionPublicKey.copyOf(),
                    ownerSigningPublicKey = ownerIdentity.signingPublicKey.copyOf(),
                    ownerSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCrypto
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeInvite(unsignedPacket),
                        signingPrivateKey = ownerSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(ownerSignature = signature)
        }

    suspend fun verifyInvite(invite: GroupInvite): Result<Unit> =
        groupCrypto.verify(
            payload = groupMembershipPayloadMapper.encodeInvite(invite),
            signature = invite.ownerSignature,
            signingPublicKey = invite.ownerSigningPublicKey
        )

    suspend fun createInviteReceived(
        invite: GroupInvite,
        receivedAtEpochMilliseconds: Long,
        memberSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupInviteReceipt> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupInviteReceipt(
                    packetId = inviteReceivedPacketId(invite.invitationId),
                    version = ProtocolVersion.CURRENT,
                    invitationId = invite.invitationId,
                    groupId = invite.groupId,
                    challenge = invite.challenge.copyOf(),
                    memberSigningPublicKey = memberSigningKeyPair.publicKey.copyOf(),
                    receivedAtEpochMilliseconds = receivedAtEpochMilliseconds,
                    memberSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCrypto
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeInviteReceived(unsignedPacket),
                        signingPrivateKey = memberSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(memberSignature = signature)
        }

    suspend fun verifyInviteReceived(receipt: GroupInviteReceipt): Result<Unit> =
        groupCrypto.verify(
            payload = groupMembershipPayloadMapper.encodeInviteReceived(receipt),
            signature = receipt.memberSignature,
            signingPublicKey = receipt.memberSigningPublicKey
        )

    suspend fun createJoinRequest(
        invitationId: String,
        groupId: String,
        challenge: ByteArray,
        memberIdentity: LocalPublicIdentity,
        memberSigningKeyPair: LocalSigningKeyPair,
        profilePicture: ProfilePictureMetadata = ProfilePictureMetadata()
    ): Result<GroupJoinRequest> =
        safeSuspendCall(logFailure = false) {
            check(memberIdentity.signingPublicKey.contentEquals(memberSigningKeyPair.publicKey)) {
                "Member signing identity does not match the local signing key"
            }

            val unsignedPacket =
                GroupJoinRequest(
                    packetId = joinRequestPacketId(invitationId),
                    version = ProtocolVersion.CURRENT,
                    invitationId = invitationId,
                    groupId = groupId,
                    profilePicture = profilePicture,
                    challenge = challenge.copyOf(),
                    memberEncryptionPublicKey = memberIdentity.encryptionPublicKey.copyOf(),
                    memberSigningPublicKey = memberIdentity.signingPublicKey.copyOf(),
                    memberSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCrypto
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeJoinRequest(unsignedPacket),
                        signingPrivateKey = memberSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(memberSignature = signature)
        }

    suspend fun verifyJoinRequest(joinRequest: GroupJoinRequest): Result<Unit> =
        groupCrypto.verify(
            payload = groupMembershipPayloadMapper.encodeJoinRequest(joinRequest),
            signature = joinRequest.memberSignature,
            signingPublicKey = joinRequest.memberSigningPublicKey
        )

    suspend fun createDecline(
        invitationId: String,
        groupId: String,
        challenge: ByteArray,
        memberSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupInviteDecline> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupInviteDecline(
                    packetId = declinePacketId(invitationId),
                    version = ProtocolVersion.CURRENT,
                    invitationId = invitationId,
                    groupId = groupId,
                    challenge = challenge.copyOf(),
                    memberSigningPublicKey = memberSigningKeyPair.publicKey.copyOf(),
                    memberSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCrypto
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeInviteDeclined(unsignedPacket),
                        signingPrivateKey = memberSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(memberSignature = signature)
        }

    suspend fun verifyDecline(decline: GroupInviteDecline): Result<Unit> =
        groupCrypto.verify(
            payload = groupMembershipPayloadMapper.encodeInviteDeclined(decline),
            signature = decline.memberSignature,
            signingPublicKey = decline.memberSigningPublicKey
        )

    suspend fun createLeaveRequest(
        invitationId: String,
        groupId: String,
        epoch: Int,
        challenge: ByteArray,
        requestedAtEpochMilliseconds: Long,
        memberSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupLeaveRequest> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupLeaveRequest(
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
                groupCrypto
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeLeaveRequest(unsignedPacket),
                        signingPrivateKey = memberSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(memberSignature = signature)
        }

    suspend fun verifyLeaveRequest(
        leaveRequest: GroupLeaveRequest,
        expectedMemberSigningPublicKey: ByteArray
    ): Result<Unit> =
        groupCrypto.verify(
            payload = groupMembershipPayloadMapper.encodeLeaveRequest(leaveRequest),
            signature = leaveRequest.memberSignature,
            signingPublicKey = expectedMemberSigningPublicKey
        )

    suspend fun createMemberPhoneNumberChanged(
        groupId: String,
        epoch: Int,
        phoneNumber: String,
        changedAtEpochMilliseconds: Long,
        adminContactId: String,
        memberSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupMemberPhoneNumberChange> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupMemberPhoneNumberChange(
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
                groupCrypto
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeMemberPhoneNumberChanged(unsignedPacket),
                        signingPrivateKey = memberSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(memberSignature = signature)
        }

    suspend fun verifyMemberPhoneNumberChanged(
        phoneNumberChange: GroupMemberPhoneNumberChange,
        expectedMemberSigningPublicKey: ByteArray
    ): Result<Unit> =
        groupCrypto.verify(
            payload = groupMembershipPayloadMapper.encodeMemberPhoneNumberChanged(phoneNumberChange),
            signature = phoneNumberChange.memberSignature,
            signingPublicKey = expectedMemberSigningPublicKey
        )

    suspend fun createReadyAcknowledgement(
        groupId: String,
        epoch: Int,
        welcomePacketId: String,
        keyConfirmation: ByteArray,
        memberSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupReadyAcknowledgement> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupReadyAcknowledgement(
                    packetId = "group-ready-$groupId-$epoch-$welcomePacketId",
                    groupId = groupId,
                    epoch = epoch,
                    welcomePacketId = welcomePacketId,
                    keyConfirmation = keyConfirmation.copyOf(),
                    memberSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                groupCrypto.sign(
                    payload = groupMembershipPayloadMapper.encodeReadyAcknowledgement(unsignedPacket),
                    signingPrivateKey = memberSigningKeyPair.privateKey
                ).getOrThrow()
            unsignedPacket.copy(memberSignature = signature)
        }

    suspend fun verifyReadyAcknowledgement(
        acknowledgement: GroupReadyAcknowledgement,
        expectedMemberSigningPublicKey: ByteArray
    ): Result<Unit> =
        groupCrypto.verify(
            payload = groupMembershipPayloadMapper.encodeReadyAcknowledgement(acknowledgement),
            signature = acknowledgement.memberSignature,
            signingPublicKey = expectedMemberSigningPublicKey
        )

    suspend fun createMemberActivated(
        groupId: String,
        epoch: Int,
        member: GroupMember,
        activatedAtEpochMilliseconds: Long,
        activationRound: Int,
        activationId: String,
        memberReferenceId: String,
        recipientContactId: String,
        ownerSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupMemberActivation> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupMemberActivation(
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
                groupCrypto
                    .sign(
                        payload = groupMembershipPayloadMapper.encodeMemberActivated(unsignedPacket),
                        signingPrivateKey = ownerSigningKeyPair.privateKey
                    ).getOrThrow()

            unsignedPacket.copy(ownerSignature = signature)
        }

    suspend fun verifyMemberActivated(
        activation: GroupMemberActivation,
        expectedOwnerSigningPublicKey: ByteArray
    ): Result<Unit> =
        groupCrypto.verify(
            payload = groupMembershipPayloadMapper.encodeMemberActivated(activation),
            signature = activation.ownerSignature,
            signingPublicKey = expectedOwnerSigningPublicKey
        )

    suspend fun createMemberActivationAcknowledgement(
        activation: GroupMemberActivation,
        acknowledgedAtEpochMilliseconds: Long,
        memberSigningKeyPair: LocalSigningKeyPair
    ): Result<GroupMemberActivationAcknowledgement> = safeSuspendCall(logFailure = false) {
        val unsigned = GroupMemberActivationAcknowledgement(
            packetId = "group-member-activation-acknowledgement-${activation.packetId}",
            groupId = activation.groupId,
            epoch = activation.epoch,
            activationPacketId = activation.packetId,
            activationId = activation.activationId,
            activationRound = activation.activationRound,
            activatedMemberSigningPublicKey = activation.member.signingPublicKey.copyOf(),
            acknowledgingMemberSigningPublicKey = memberSigningKeyPair.publicKey.copyOf(),
            acknowledgedAtEpochMilliseconds = acknowledgedAtEpochMilliseconds,
            memberSignature = UNSIGNED_PACKET_MARKER
        )
        val signature = groupCrypto.sign(
            payload = groupMembershipPayloadMapper.encodeMemberActivationAcknowledgement(unsigned),
            signingPrivateKey = memberSigningKeyPair.privateKey
        ).getOrThrow()
        unsigned.copy(memberSignature = signature)
    }

    suspend fun verifyMemberActivationAcknowledgement(
        acknowledgement: GroupMemberActivationAcknowledgement,
        expectedMemberSigningPublicKey: ByteArray
    ): Result<Unit> =
        groupCrypto.verify(
            payload = groupMembershipPayloadMapper.encodeMemberActivationAcknowledgement(acknowledgement),
            signature = acknowledgement.memberSignature,
            signingPublicKey = expectedMemberSigningPublicKey
        )

    suspend fun verifyMemberRemoved(
        removal: GroupMemberRemoval,
        expectedOwnerSigningPublicKey: ByteArray
    ): Result<Unit> =
        groupCrypto.verify(
            payload = groupMembershipPayloadMapper.encodeMemberRemoved(removal),
            signature = removal.ownerSignature,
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
    ): Result<GroupMemberRemoval> =
        safeSuspendCall(logFailure = false) {
            val unsignedPacket =
                GroupMemberRemoval(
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
                groupCrypto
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
