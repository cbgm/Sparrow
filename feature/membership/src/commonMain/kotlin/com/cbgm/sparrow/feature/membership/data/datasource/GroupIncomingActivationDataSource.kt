package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.data.database.entity.GroupMemberKeyEntity
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipEventDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.data.dto.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipStatusMapper
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase
import com.cbgm.sparrow.protocol.codec.invoke
import com.cbgm.sparrow.protocol.packet.GroupMemberActivatedPacket

/** Validates and applies only Membership-owned state for an incoming activation. */
internal class GroupIncomingActivationDataSource(
    private val securityStore: GroupSecurityStoreDataSource,
    private val membershipStore: GroupMembershipStoreDataSource,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource,
    private val enqueueProtocolPacket: EnqueueProtocolPacketUseCase,
    private val groupMembershipLock: GroupMembershipLock
) {
    suspend fun authorize(
        packet: GroupMemberActivatedPacket,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray,
        transportMode: String,
        localIdentity: LocalGroupIdentity
    ): Boolean {
        check(transportMode == "SEALED_BOX") {
            "Group member activation requires encrypted transport"
        }
        val state = securityStore.findState(packet.groupId)
            ?: error("Group security state was not found")
        check(state.currentEpoch == packet.epoch) {
            "Group member activation uses the wrong epoch"
        }
        val admin = securityStore.findMemberKey(packet.groupId, state.currentEpoch, ownerContactId)
            ?: error("Group update sender is not part of the current epoch")
        check(admin.role.isGroupAdminRole()) { "Group update sender is not an admin" }
        check(admin.signingPublicKey.contentEquals(ownerSigningPublicKey)) {
            "Group admin signing identity changed"
        }
        groupMembershipPacketDataSource.verifyMemberActivated(packet, ownerSigningPublicKey).getOrThrow()
        val localPublicIdentity = localIdentity.publicIdentity
        return packet.member.encryptionPublicKey.contentEquals(localPublicIdentity.encryptionPublicKey) &&
            packet.member.signingPublicKey.contentEquals(localPublicIdentity.signingPublicKey)
    }

    suspend fun apply(
        packet: GroupMemberActivatedPacket,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray,
        transportMode: String,
        memberContactId: String?,
        receivedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Boolean = groupMembershipLock.withLock {
        val local = authorize(packet, ownerContactId, ownerSigningPublicKey, transportMode, localIdentity = localIdentity)
        if (local) {
            check(packet.activationRound == GroupMemberActivatedPacket.FINAL_ROUND) {
                "Local group membership requires a final activation"
            }
            val membership = membershipStore.findByGroupAndContact(packet.groupId, ownerContactId)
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
                    packet.activatedAtEpochMilliseconds,
                    receivedAtEpochMilliseconds
                )
            )
            check(updated == 1) { "Group membership changed while activation was applied" }
            return@withLock true
        }

        val contactId = requireNotNull(memberContactId) { "Activated group member contact was not resolved" }
        val oldKey = securityStore.findMemberKey(packet.groupId, packet.epoch, contactId)
        if (oldKey != null) {
            check(oldKey.encryptionPublicKey.contentEquals(packet.member.encryptionPublicKey)) {
                "Activated group member encryption key changed"
            }
            check(oldKey.signingPublicKey.contentEquals(packet.member.signingPublicKey)) {
                "Activated group member signing key changed"
            }
        }
        securityStore.upsertMemberKey(
            GroupMemberKeyEntity(
                groupId = packet.groupId,
                epoch = packet.epoch,
                contactId = contactId,
                encryptionPublicKey = packet.member.encryptionPublicKey.copyOf(),
                signingPublicKey = packet.member.signingPublicKey.copyOf(),
                role = packet.member.role,
                phoneNumber = packet.member.phoneNumber ?: oldKey?.phoneNumber
            )
        )
        if (packet.activationRound > GroupMemberActivatedPacket.FINAL_ROUND) {
            val acknowledgement = groupMembershipPacketDataSource.createMemberActivationAcknowledgement(
                activationPacket = packet,
                acknowledgedAtEpochMilliseconds = receivedAtEpochMilliseconds,
                memberSigningKeyPair = localIdentity.signingKeyPair
            ).getOrThrow()
            enqueueProtocolPacket(ownerContactId, acknowledgement).getOrThrow()
        }
        false
    }
}
