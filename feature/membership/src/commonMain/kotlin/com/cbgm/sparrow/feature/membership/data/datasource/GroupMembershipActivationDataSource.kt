package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.entity.GroupMemberKeyEntity
import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipEventDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.data.dto.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipStatusMapper
import com.cbgm.sparrow.feature.membership.domain.model.GroupMember
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberActivation
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberActivationAcknowledgement
import com.cbgm.sparrow.feature.membership.domain.model.GroupReadyAcknowledgement
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity

@Suppress("LongParameterList")
internal class GroupMembershipActivationDataSource(
    private val membershipStore: GroupMembershipStoreDataSource,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource,
    private val groupMembershipLock: GroupMembershipLock,
    private val securityStore: GroupSecurityStoreDataSource,
    private val epochSecurity: GroupEpochSecurityDataSource,
    private val pendingGroupPacketLocalDataSource: PendingGroupPacketLocalDataSource
) {
    suspend fun receiveReadyAcknowledgement(
        memberContactId: String,
        acknowledgement: GroupReadyAcknowledgement,
        receivedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            groupMembershipLock.withLock {
                // A later accepted member may already have rotated the group to a
                // newer epoch. The previous epoch key was intentionally pruned:
                // its late ACK cannot activate anyone or be applied to the new epoch.
                // The latest signed welcome will generate a ready ACK for that epoch.
                val currentEpoch = securityStore.findCurrentEpoch(acknowledgement.groupId)
                    ?: error("Group security state was not found")
                if (acknowledgement.epoch < currentEpoch) return@withLock
                check(acknowledgement.epoch == currentEpoch) {
                    "Ready acknowledgement uses a future group epoch"
                }

                val membership = membershipStore.findByGroupAndContact(acknowledgement.groupId, memberContactId)
                validateReadyAcknowledgement(memberContactId, acknowledgement, membership)
                if (!shouldActivateReadyMember(memberContactId, acknowledgement.groupId, membership)) {
                    return@withLock
                }
                // Verification and activation share the membership lock with owner
                // epoch rotation. Never load a pruned key before checking the epoch.
                epochSecurity.verifyKeyConfirmation(acknowledgement.groupId, acknowledgement.epoch, acknowledgement.keyConfirmation)

                val activationTimestamp =
                    maxOf(requireNotNull(membership).createdAtEpochMilliseconds, receivedAtEpochMilliseconds)
                sendActivationPackets(
                    memberContactId = memberContactId,
                    acknowledgement = acknowledgement,
                    activationTimestamp = activationTimestamp,
                    localIdentity = localIdentity
                )
                markMemberActive(membership, activationTimestamp)
            }
        }

    private suspend fun validateReadyAcknowledgement(
        memberContactId: String,
        acknowledgement: GroupReadyAcknowledgement,
        membership: GroupMembershipEntity?
    ) {
        val referenceId = membership?.sourceInvitationId ?: "member-$memberContactId"
        val memberKey =
            securityStore.findMemberKey(
                groupId = acknowledgement.groupId,
                epoch = acknowledgement.epoch,
                contactId = memberContactId
            ) ?: error("Group member signing identity was not found")
        val expectedWelcomePacketId =
            groupMembershipPacketDataSource.welcomePacketId(
                groupId = acknowledgement.groupId,
                invitationId = referenceId,
                epoch = acknowledgement.epoch
            )
        check(acknowledgement.welcomePacketId == expectedWelcomePacketId) {
            "Ready acknowledgement references the wrong welcome"
        }
        groupMembershipPacketDataSource
            .verifyReadyAcknowledgement(acknowledgement, memberKey.signingPublicKey)
            .getOrThrow()
        val state = securityStore.findState(acknowledgement.groupId)
            ?: error("Group security state was not found")
        check(state.currentEpoch == acknowledgement.epoch) {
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
        acknowledgement: GroupReadyAcknowledgement,
        activationTimestamp: Long,
        localIdentity: LocalGroupIdentity
    ) {
        val memberKeys = securityStore.findMemberKeys(acknowledgement.groupId, acknowledgement.epoch)
        val activatedMember =
            memberKeys.singleOrNull { memberKey -> memberKey.contactId == memberContactId }
                ?: error("Activated group member is not part of the current group epoch")
        val adminSigningKeyPair = localIdentity.signingKeyPair
        val packetsByContactId = linkedMapOf<String, GroupMemberActivation>()
        val previousEpochKeys = if (acknowledgement.epoch > 1) {
            securityStore.findMemberKeys(acknowledgement.groupId, acknowledgement.epoch - 1)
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
                    acknowledgement.groupId,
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
                        groupId = acknowledgement.groupId,
                        epoch = acknowledgement.epoch,
                        activationId = acknowledgement.packetId,
                        activatedAtEpochMilliseconds = activationTimestamp,
                        activationRound = GroupMemberActivation.DISCOVERY_ROUND,
                        member = activatedMember,
                        recipientContactId = activeMember.contactId,
                        ownerSigningKeyPair = adminSigningKeyPair
                    )
            }

        packetsByContactId[memberContactId] =
            createMemberActivation(
                groupId = acknowledgement.groupId,
                epoch = acknowledgement.epoch,
                activationId = acknowledgement.packetId,
                activatedAtEpochMilliseconds = activationTimestamp,
                activationRound = GroupMemberActivation.FINAL_ROUND,
                member = activatedMember,
                recipientContactId = memberContactId,
                ownerSigningKeyPair = adminSigningKeyPair
            )

        pendingGroupPacketLocalDataSource.saveMessages(packetsByContactId).getOrThrow()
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
        acknowledgement: GroupMemberActivationAcknowledgement,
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
                    securityStore.findState(acknowledgement.groupId)
                        ?: error("Group security state was not found")
                check(securityState.currentEpoch == acknowledgement.epoch) {
                    "Group member activation acknowledgement uses the wrong epoch"
                }
                check(securityState.localRole.isGroupAdminRole()) {
                    "Only a group admin may receive member activation acknowledgements"
                }

                val memberKeys = securityStore.findMemberKeys(acknowledgement.groupId, acknowledgement.epoch)
                val acknowledgingMember =
                    memberKeys.firstOrNull { memberKey -> memberKey.contactId == acknowledgingContactId }
                        ?: error("Acknowledging group member was not found")
                check(
                    acknowledgingMember.signingPublicKey.contentEquals(
                        acknowledgement.acknowledgingMemberSigningPublicKey
                    )
                ) {
                    "Acknowledgement signing identity does not match the group member"
                }
                groupMembershipPacketDataSource
                    .verifyMemberActivationAcknowledgement(
                        acknowledgement = acknowledgement,
                        expectedMemberSigningPublicKey = acknowledgingMember.signingPublicKey
                    ).getOrThrow()

                val activatedMember =
                    memberKeys.singleOrNull { memberKey ->
                        memberKey.signingPublicKey.contentEquals(acknowledgement.activatedMemberSigningPublicKey)
                    } ?: error("Activated group member was not found")
                check(activatedMember.contactId != acknowledgingContactId) {
                    "A group member cannot acknowledge its own activation"
                }

                sendActivationAcknowledgementFollowUp(
                    acknowledgement = acknowledgement,
                    acknowledgingMember = acknowledgingMember,
                    activatedMember = activatedMember,
                    localIdentity = localIdentity
                )
            }
        }

    private suspend fun sendActivationAcknowledgementFollowUp(
        acknowledgement: GroupMemberActivationAcknowledgement,
        acknowledgingMember: GroupMemberKeyEntity,
        activatedMember: GroupMemberKeyEntity,
        localIdentity: LocalGroupIdentity
    ) {
        val adminSigningKeyPair = localIdentity.signingKeyPair
        val acknowledgedAt = acknowledgement.acknowledgedAtEpochMilliseconds

        when (acknowledgement.activationRound) {
            GroupMemberActivation.DISCOVERY_ROUND ->
                pendingGroupPacketLocalDataSource.saveMessages(
                    mapOf(
                        activatedMember.contactId to
                            createMemberActivation(
                                groupId = acknowledgement.groupId,
                                epoch = acknowledgement.epoch,
                                activationId = acknowledgement.activationId,
                                activatedAtEpochMilliseconds = acknowledgedAt,
                                activationRound = GroupMemberActivation.RECIPROCAL_ROUND,
                                member = acknowledgingMember,
                                recipientContactId = activatedMember.contactId,
                                ownerSigningKeyPair = adminSigningKeyPair
                            )
                    )
                ).getOrThrow()

            GroupMemberActivation.RECIPROCAL_ROUND ->
                pendingGroupPacketLocalDataSource.saveMessages(
                    linkedMapOf(
                        acknowledgingMember.contactId to
                            createMemberActivation(
                                groupId = acknowledgement.groupId,
                                epoch = acknowledgement.epoch,
                                activationId = acknowledgement.activationId,
                                activatedAtEpochMilliseconds = acknowledgedAt,
                                activationRound = GroupMemberActivation.FINAL_ROUND,
                                member = activatedMember,
                                recipientContactId = acknowledgingMember.contactId,
                                ownerSigningKeyPair = adminSigningKeyPair
                            ),
                        activatedMember.contactId to
                            createMemberActivation(
                                groupId = acknowledgement.groupId,
                                epoch = acknowledgement.epoch,
                                activationId = acknowledgement.activationId,
                                activatedAtEpochMilliseconds = acknowledgedAt,
                                activationRound = GroupMemberActivation.FINAL_ROUND,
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
    ): GroupMemberActivation =
        groupMembershipPacketDataSource
            .createMemberActivated(
                groupId = groupId,
                epoch = epoch,
                member =
                    GroupMember(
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
