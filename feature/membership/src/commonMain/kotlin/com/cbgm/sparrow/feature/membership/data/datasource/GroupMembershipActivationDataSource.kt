package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.entity.GroupMemberKeyEntity
import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipEventDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.data.dto.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.data.engine.GroupPacketBroadcaster
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipStatusMapper
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.protocol.packet.GroupMemberActivatedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivationAcknowledgementPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberPayload
import com.cbgm.sparrow.protocol.packet.GroupReadyAcknowledgementPacket

@Suppress("LongParameterList")
internal class GroupMembershipActivationDataSource(
    private val membershipStore: GroupMembershipStoreDataSource,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource,
    private val groupMembershipLock: GroupMembershipLock,
    private val securityStore: GroupSecurityStoreDataSource,
    private val epochSecurity: GroupEpochSecurityDataSource,
    private val groupPacketBroadcaster: GroupPacketBroadcaster
) {
    suspend fun receiveReadyAcknowledgement(
        memberContactId: String,
        packet: GroupReadyAcknowledgementPacket,
        receivedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            groupMembershipLock.withLock {
                // A later accepted member may already have rotated the group to a
                // newer epoch. The previous epoch key was intentionally pruned:
                // its late ACK cannot activate anyone or be applied to the new epoch.
                // The latest signed welcome will generate a ready ACK for that epoch.
                val currentEpoch = securityStore.findCurrentEpoch(packet.groupId)
                    ?: error("Group security state was not found")
                if (packet.epoch < currentEpoch) return@withLock
                check(packet.epoch == currentEpoch) {
                    "Ready acknowledgement uses a future group epoch"
                }

                val membership = membershipStore.findByGroupAndContact(packet.groupId, memberContactId)
                validateReadyAcknowledgement(memberContactId, packet, membership)
                if (!shouldActivateReadyMember(memberContactId, packet.groupId, membership)) {
                    return@withLock
                }
                // Verification and activation share the membership lock with owner
                // epoch rotation. Never load a pruned key before checking the epoch.
                epochSecurity.verifyKeyConfirmation(packet.groupId, packet.epoch, packet.keyConfirmation)

                val activationTimestamp =
                    maxOf(requireNotNull(membership).createdAtEpochMilliseconds, receivedAtEpochMilliseconds)
                sendActivationPackets(
                    memberContactId = memberContactId,
                    packet = packet,
                    activationTimestamp = activationTimestamp,
                    localIdentity = localIdentity
                )
                markMemberActive(membership, activationTimestamp)
            }
        }

    private suspend fun validateReadyAcknowledgement(
        memberContactId: String,
        packet: GroupReadyAcknowledgementPacket,
        membership: GroupMembershipEntity?
    ) {
        val referenceId = membership?.sourceInvitationId ?: "member-$memberContactId"
        val memberKey =
            securityStore.findMemberKey(
                groupId = packet.groupId,
                epoch = packet.epoch,
                contactId = memberContactId
            ) ?: error("Group member signing identity was not found")
        val expectedWelcomePacketId =
            groupMembershipPacketDataSource.welcomePacketId(
                groupId = packet.groupId,
                invitationId = referenceId,
                epoch = packet.epoch
            )
        check(packet.welcomePacketId == expectedWelcomePacketId) {
            "Ready acknowledgement references the wrong welcome"
        }
        groupMembershipPacketDataSource
            .verifyReadyAcknowledgement(packet, memberKey.signingPublicKey)
            .getOrThrow()
        val state = securityStore.findState(packet.groupId)
            ?: error("Group security state was not found")
        check(state.currentEpoch == packet.epoch) {
            "Ready acknowledgement uses a non-current group epoch"
        }
    }

    private suspend fun shouldActivateReadyMember(
        memberContactId: String,
        groupId: String,
        membership: GroupMembershipEntity?
    ): Boolean {
        if (membership == null) {
            val state = securityStore.findState(groupId) ?: error("Group security state was not found")
            check(securityStore.findMemberKey(groupId, state.currentEpoch, memberContactId) != null) {
                "Ready acknowledgement came from a non-member"
            }
            return false
        }
        if (membership.status == GroupMembershipStatusDto.ACTIVE.name) return false
        check(membership.status == GroupMembershipStatusDto.WELCOME_SENT.name) {
            "Group member is not waiting for a ready acknowledgement"
        }
        return true
    }

    private suspend fun sendActivationPackets(
        memberContactId: String,
        packet: GroupReadyAcknowledgementPacket,
        activationTimestamp: Long,
        localIdentity: LocalGroupIdentity
    ) {
        val memberKeys = securityStore.findMemberKeys(packet.groupId, packet.epoch)
        val activatedMember =
            memberKeys.singleOrNull { memberKey -> memberKey.contactId == memberContactId }
                ?: error("Activated group member is not part of the current group epoch")
        val adminSigningKeyPair = localIdentity.signingKeyPair
        val packetsByContactId = linkedMapOf<String, GroupMemberActivatedPacket>()
        val previousEpochKeys = if (packet.epoch > 1) {
            securityStore.findMemberKeys(packet.groupId, packet.epoch - 1)
                .associateBy { it.contactId }
        } else {
            emptyMap()
        }

        memberKeys
            .filterNot { memberKey -> memberKey.contactId == memberContactId }
            .forEach { activeMember ->
                // A current-epoch key may belong to a still-pending invitation.
                // Prefer the authoritative ACTIVE handshake where we own one.
                // Existing peers who joined through another admin may have no
                // owner-side handshake on this device; their key must already
                // have existed unchanged in the PREVIOUS epoch to be notified.
                val existingMembership = membershipStore.findByGroupAndContact(
                    packet.groupId,
                    activeMember.contactId
                )
                if (existingMembership != null) {
                    if (existingMembership.status != GroupMembershipStatusDto.ACTIVE.name) {
                        return@forEach
                    }
                } else {
                    val previousKey = previousEpochKeys[activeMember.contactId]
                        ?: return@forEach
                    if (!previousKey.signingPublicKey.contentEquals(activeMember.signingPublicKey) ||
                        !previousKey.encryptionPublicKey.contentEquals(activeMember.encryptionPublicKey)
                    ) {
                        return@forEach
                    }
                }
                packetsByContactId[activeMember.contactId] =
                    createMemberActivation(
                        groupId = packet.groupId,
                        epoch = packet.epoch,
                        activationId = packet.packetId,
                        activatedAtEpochMilliseconds = activationTimestamp,
                        activationRound = GroupMemberActivatedPacket.DISCOVERY_ROUND,
                        member = activatedMember,
                        recipientContactId = activeMember.contactId,
                        ownerSigningKeyPair = adminSigningKeyPair
                    )
            }

        packetsByContactId[memberContactId] =
            createMemberActivation(
                groupId = packet.groupId,
                epoch = packet.epoch,
                activationId = packet.packetId,
                activatedAtEpochMilliseconds = activationTimestamp,
                activationRound = GroupMemberActivatedPacket.FINAL_ROUND,
                member = activatedMember,
                recipientContactId = memberContactId,
                ownerSigningKeyPair = adminSigningKeyPair
            )

        groupPacketBroadcaster.enqueueAll(packetsByContactId).getOrThrow()
    }

    private suspend fun markMemberActive(
        membership: GroupMembershipEntity,
        activationTimestamp: Long
    ) {
        val updated =
            membershipStore.updateStatus(
                membershipId = membership.membershipId,
                expectedStatus = GroupMembershipStatusDto.WELCOME_SENT.name,
                newStatus =
                    GroupMembershipStatusMapper.transition(
                        membership.status,
                        GroupMembershipEventDto.MEMBER_READY
                    ).name,
                updatedAt = activationTimestamp
            )
        check(updated == 1) { "Group membership changed while readiness was applied" }
    }

    suspend fun receiveMemberActivationAcknowledgement(
        packet: GroupMemberActivationAcknowledgementPacket,
        acknowledgingContactId: String,
        transportMode: String,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            groupMembershipLock.withLock {
                check(transportMode == SEALED_BOX_TRANSPORT_MODE) {
                    "Group member activation acknowledgement requires encrypted transport"
                }
                val securityState =
                    securityStore.findState(packet.groupId)
                        ?: error("Group security state was not found")
                check(securityState.currentEpoch == packet.epoch) {
                    "Group member activation acknowledgement uses the wrong epoch"
                }
                check(securityState.localRole.isGroupAdminRole()) {
                    "Only a group admin may receive member activation acknowledgements"
                }

                val memberKeys = securityStore.findMemberKeys(packet.groupId, packet.epoch)
                val acknowledgingMember =
                    memberKeys.firstOrNull { memberKey -> memberKey.contactId == acknowledgingContactId }
                        ?: error("Acknowledging group member was not found")
                check(
                    acknowledgingMember.signingPublicKey.contentEquals(
                        packet.acknowledgingMemberSigningPublicKey
                    )
                ) {
                    "Acknowledgement signing identity does not match the group member"
                }
                groupMembershipPacketDataSource
                    .verifyMemberActivationAcknowledgement(
                        packet = packet,
                        expectedMemberSigningPublicKey = acknowledgingMember.signingPublicKey
                    ).getOrThrow()

                val activatedMember =
                    memberKeys.singleOrNull { memberKey ->
                        memberKey.signingPublicKey.contentEquals(packet.activatedMemberSigningPublicKey)
                    } ?: error("Activated group member was not found")
                check(activatedMember.contactId != acknowledgingContactId) {
                    "A group member cannot acknowledge its own activation"
                }

                sendActivationAcknowledgementFollowUp(
                    packet = packet,
                    acknowledgingMember = acknowledgingMember,
                    activatedMember = activatedMember,
                    localIdentity = localIdentity
                )
            }
        }

    private suspend fun sendActivationAcknowledgementFollowUp(
        packet: GroupMemberActivationAcknowledgementPacket,
        acknowledgingMember: GroupMemberKeyEntity,
        activatedMember: GroupMemberKeyEntity,
        localIdentity: LocalGroupIdentity
    ) {
        val adminSigningKeyPair = localIdentity.signingKeyPair
        val acknowledgedAt = packet.acknowledgedAtEpochMilliseconds

        when (packet.activationRound) {
            GroupMemberActivatedPacket.DISCOVERY_ROUND ->
                groupPacketBroadcaster
                    .enqueueAll(
                        mapOf(
                            activatedMember.contactId to
                                createMemberActivation(
                                    groupId = packet.groupId,
                                    epoch = packet.epoch,
                                    activationId = packet.activationId,
                                    activatedAtEpochMilliseconds = acknowledgedAt,
                                    activationRound = GroupMemberActivatedPacket.RECIPROCAL_ROUND,
                                    member = acknowledgingMember,
                                    recipientContactId = activatedMember.contactId,
                                    ownerSigningKeyPair = adminSigningKeyPair
                                )
                        )
                    ).getOrThrow()

            GroupMemberActivatedPacket.RECIPROCAL_ROUND ->
                groupPacketBroadcaster
                    .enqueueAll(
                        linkedMapOf(
                            acknowledgingMember.contactId to
                                createMemberActivation(
                                    groupId = packet.groupId,
                                    epoch = packet.epoch,
                                    activationId = packet.activationId,
                                    activatedAtEpochMilliseconds = acknowledgedAt,
                                    activationRound = GroupMemberActivatedPacket.FINAL_ROUND,
                                    member = activatedMember,
                                    recipientContactId = acknowledgingMember.contactId,
                                    ownerSigningKeyPair = adminSigningKeyPair
                                ),
                            activatedMember.contactId to
                                createMemberActivation(
                                    groupId = packet.groupId,
                                    epoch = packet.epoch,
                                    activationId = packet.activationId,
                                    activatedAtEpochMilliseconds = acknowledgedAt,
                                    activationRound = GroupMemberActivatedPacket.FINAL_ROUND,
                                    member = acknowledgingMember,
                                    recipientContactId = activatedMember.contactId,
                                    ownerSigningKeyPair = adminSigningKeyPair
                                )
                        )
                    ).getOrThrow()

            else -> error("Unsupported member activation acknowledgement round")
        }
    }

    private suspend fun createMemberActivation(
        groupId: String,
        epoch: Int,
        activationId: String,
        activatedAtEpochMilliseconds: Long,
        activationRound: Int,
        member: GroupMemberKeyEntity,
        recipientContactId: String,
        ownerSigningKeyPair: LocalSigningKeyPair
    ): GroupMemberActivatedPacket =
        groupMembershipPacketDataSource
            .createMemberActivated(
                groupId = groupId,
                epoch = epoch,
                member =
                    GroupMemberPayload(
                        displayName = null,
                        encryptionPublicKey = member.encryptionPublicKey.copyOf(),
                        signingPublicKey = member.signingPublicKey.copyOf(),
                        role = member.role,
                        phoneNumber = member.phoneNumber
                    ),
                activatedAtEpochMilliseconds = activatedAtEpochMilliseconds,
                activationRound = activationRound,
                activationId = activationId,
                memberReferenceId = member.contactId,
                recipientContactId = recipientContactId,
                ownerSigningKeyPair = ownerSigningKeyPair
            ).getOrThrow()

    private companion object {
        const val SEALED_BOX_TRANSPORT_MODE = "SEALED_BOX"
    }
}
