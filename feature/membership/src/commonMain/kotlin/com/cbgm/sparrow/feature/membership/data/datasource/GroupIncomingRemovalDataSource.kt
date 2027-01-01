package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.data.database.dao.GroupMembershipDao
import com.cbgm.sparrow.data.database.dao.GroupSecurityDao
import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.crypto.GroupKeyStore
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipEventDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.data.dto.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipStatusMapper
import com.cbgm.sparrow.feature.membership.data.mapper.PendingGroupRemovalMapper
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.protocol.packet.GroupMemberRemovedPacket

/** Membership alone validates removal authority and advances its persisted membership state. */
internal class GroupIncomingRemovalDataSource(
    private val groupMembershipDao: GroupMembershipDao,
    private val groupSecurityDao: GroupSecurityDao,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource,
    private val securityStore: GroupSecurityStoreDataSource,
    private val groupKeyStore: GroupKeyStore
) {
    suspend fun authorize(
        packet: GroupMemberRemovedPacket,
        senderContactId: String,
        localIdentity: LocalGroupIdentity
    ): Boolean {
        if (packet.epoch == GroupMemberRemovedPacket.PENDING_INVITATION_EPOCH) {
            val membership = groupMembershipDao.findBySourceInvitationId(packet.invitationId)
            val signingKey = PendingGroupRemovalMapper.signingKey(packet, senderContactId, membership)
                ?: return false
            groupMembershipPacketDataSource.verifyMemberRemoved(packet, signingKey).getOrThrow()
            return true
        }
        val state = groupSecurityDao.findState(packet.groupId)
            ?: error("Group security state was not found")
        val authority = groupSecurityDao.findMemberKey(packet.groupId, state.currentEpoch, senderContactId)
            ?: error("Group removal sender is not part of the current epoch")
        check(authority.role.isGroupAdminRole()) { "Group update sender is not an admin" }
        val expectedSigningKey = authority.signingPublicKey
        groupMembershipPacketDataSource.verifyMemberRemoved(packet, expectedSigningKey).getOrThrow()
        val active = securityStore.findState(packet.groupId)
        val localSigningPublicKey = localIdentity.publicIdentity.signingPublicKey
        if (active != null) {
            check(packet.epoch > active.currentEpoch) { "Group removal must reference a later epoch" }
            check(active.localSigningPublicKey.contentEquals(localSigningPublicKey)) {
                "Local group identity does not match the current security state"
            }
        }
        check(packet.removedMemberSigningPublicKey.contentEquals(localSigningPublicKey)) {
            "Group removal targets a different member"
        }
        return true
    }

    suspend fun complete(packet: GroupMemberRemovedPacket) {
        groupKeyStore.deleteGroup(packet.groupId)
        securityStore.deleteGroup(packet.groupId)
        val membership: GroupMembershipEntity =
            groupMembershipDao.findBySourceInvitationId(packet.invitationId) ?: return
        if (membership.status == GroupMembershipStatusDto.REMOVED.name) return
        groupMembershipDao.updateStatus(
            membershipId = membership.membershipId,
            expectedStatus = membership.status,
            newStatus = GroupMembershipStatusMapper.transition(
                membership.status,
                GroupMembershipEventDto.REMOVE
            ).name,
            updatedAt = packet.removedAtEpochMilliseconds
        )
    }
}
