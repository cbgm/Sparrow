package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.data.database.entity.GroupMemberKeyEntity
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipEventDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.data.dto.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipStatusMapper
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberActivation
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity

/** Validates and applies only Membership-owned state for an incoming activation. */
internal class GroupIncomingActivationDataSource(
    private val securityStore: GroupSecurityStoreDataSource,
    private val membershipStore: GroupMembershipStoreDataSource,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource,
    private val pendingGroupPacketLocalDataSource: PendingGroupPacketLocalDataSource,
    private val groupMembershipLock: GroupMembershipLock
) {
    suspend fun authorize(
        activation: GroupMemberActivation,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray,
        transportMode: String,
        localIdentity: LocalGroupIdentity
    ): Boolean {
        check(transportMode == "SEALED_BOX") {
            "Group member activation requires encrypted transport"
        }
        val state = securityStore.findState(activation.groupId)
            ?: error("Group security state was not found")
        check(state.currentEpoch == activation.epoch) {
            "Group member activation uses the wrong epoch"
        }
        val admin = securityStore.findMemberKey(activation.groupId, state.currentEpoch, ownerContactId)
            ?: error("Group update sender is not part of the current epoch")
        check(admin.role.isGroupAdminRole()) { "Group update sender is not an admin" }
        check(admin.signingPublicKey.contentEquals(ownerSigningPublicKey)) {
            "Group admin signing identity changed"
        }
        groupMembershipPacketDataSource.verifyMemberActivated(activation, ownerSigningPublicKey).getOrThrow()
        val localPublicIdentity = localIdentity.publicIdentity
        return activation.member.encryptionPublicKey.contentEquals(localPublicIdentity.encryptionPublicKey) &&
            activation.member.signingPublicKey.contentEquals(localPublicIdentity.signingPublicKey)
    }

    suspend fun apply(
        activation: GroupMemberActivation,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray,
        transportMode: String,
        memberContactId: String?,
        receivedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Boolean = groupMembershipLock.withLock {
        val local = authorize(activation, ownerContactId, ownerSigningPublicKey, transportMode, localIdentity = localIdentity)
        if (local) {
            check(activation.activationRound == GroupMemberActivation.FINAL_ROUND) {
                "Local group membership requires a final activation"
            }
            val membership = membershipStore.findByGroupAndContact(activation.groupId, ownerContactId)
                ?: return@withLock true
            if (membership.status == GroupMembershipStatusDto.ACTIVE.name) return@withLock true
            check(membership.status == GroupMembershipStatusDto.WAITING_FOR_ACTIVATION.name) {
                "Group membership was activated from status ${membership.status}"
            }
            val updated = membershipStore.updateStatus(
                membershipId = membership.membershipId,
                expectedStatus = GroupMembershipStatusDto.WAITING_FOR_ACTIVATION.name,
                newStatus = GroupMembershipStatusMapper.transition(
                    membership.status,
                    GroupMembershipEventDto.MEMBER_ACTIVATED
                ).name,
                updatedAt = maxOf(
                    membership.createdAtEpochMilliseconds,
                    activation.activatedAtEpochMilliseconds,
                    receivedAtEpochMilliseconds
                )
            )
            check(updated == 1) { "Group membership changed while activation was applied" }
            return@withLock true
        }

        val contactId = requireNotNull(memberContactId) { "Activated group member contact was not resolved" }
        val oldKey = securityStore.findMemberKey(activation.groupId, activation.epoch, contactId)
        if (oldKey != null) {
            check(oldKey.encryptionPublicKey.contentEquals(activation.member.encryptionPublicKey)) {
                "Activated group member encryption key changed"
            }
            check(oldKey.signingPublicKey.contentEquals(activation.member.signingPublicKey)) {
                "Activated group member signing key changed"
            }
        }
        securityStore.upsertMemberKey(
            GroupMemberKeyEntity(
                groupId = activation.groupId,
                epoch = activation.epoch,
                contactId = contactId,
                encryptionPublicKey = activation.member.encryptionPublicKey.copyOf(),
                signingPublicKey = activation.member.signingPublicKey.copyOf(),
                role = activation.member.role,
                phoneNumber = activation.member.phoneNumber ?: oldKey?.phoneNumber
            )
        )
        if (activation.activationRound > GroupMemberActivation.FINAL_ROUND) {
            val acknowledgement = groupMembershipPacketDataSource.createMemberActivationAcknowledgement(
                activation = activation,
                acknowledgedAtEpochMilliseconds = receivedAtEpochMilliseconds,
                memberSigningKeyPair = localIdentity.signingKeyPair
            ).getOrThrow()
            pendingGroupPacketLocalDataSource.saveMessage(ownerContactId, acknowledgement).getOrThrow()
        }
        false
    }
}
