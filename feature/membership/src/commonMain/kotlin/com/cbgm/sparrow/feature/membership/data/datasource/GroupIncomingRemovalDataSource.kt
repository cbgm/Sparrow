package com.cbgm.sparrow.feature.membership.data.datasource
import com.cbgm.sparrow.data.database.dao.GroupMembershipDao
import com.cbgm.sparrow.data.database.dao.GroupSecurityDao
import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipEventDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.data.dto.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipStatusMapper
import com.cbgm.sparrow.feature.membership.data.mapper.PendingGroupRemovalMapper
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemoval
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity

/** Membership alone validates removal authority and advances its persisted membership state. */
internal class GroupIncomingRemovalDataSource(
    private val groupMembershipDao: GroupMembershipDao,
    private val groupSecurityDao: GroupSecurityDao,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource,
    private val securityStore: GroupSecurityStoreDataSource,
    private val groupKeyLocalDataSource: GroupKeyLocalDataSource
) {
    suspend fun authorize(
        removal: GroupMemberRemoval,
        senderContactId: String,
        localIdentity: LocalGroupIdentity
    ): Boolean {
        if (removal.epoch == GroupMemberRemoval.PENDING_INVITATION_EPOCH) {
            val membership = groupMembershipDao.findBySourceInvitationId(removal.invitationId)
            val signingKey = PendingGroupRemovalMapper.signingKey(removal, senderContactId, membership)
                ?: return false
            groupMembershipPacketDataSource.verifyMemberRemoved(removal, signingKey).getOrThrow()
            return true
        }
        val state = groupSecurityDao.findState(removal.groupId)
            ?: error("Group security state was not found")
        val authority = groupSecurityDao.findMemberKey(removal.groupId, state.currentEpoch, senderContactId)
            ?: error("Group removal sender is not part of the current epoch")
        check(authority.role.isGroupAdminRole()) { "Group update sender is not an admin" }
        val expectedSigningKey = authority.signingPublicKey
        groupMembershipPacketDataSource.verifyMemberRemoved(removal, expectedSigningKey).getOrThrow()
        val active = securityStore.findState(removal.groupId)
        val localSigningPublicKey = localIdentity.publicIdentity.signingPublicKey
        if (active != null) {
            check(removal.epoch > active.currentEpoch) { "Group removal must reference a later epoch" }
            check(active.localSigningPublicKey.contentEquals(localSigningPublicKey)) {
                "Local group identity does not match the current security state"
            }
        }
        check(removal.removedMemberSigningPublicKey.contentEquals(localSigningPublicKey)) {
            "Group removal targets a different member"
        }
        return true
    }

    suspend fun complete(removal: GroupMemberRemoval) {
        groupKeyLocalDataSource.deleteGroup(removal.groupId)
        securityStore.deleteGroup(removal.groupId)
        val membership: GroupMembershipEntity =
            groupMembershipDao.findBySourceInvitationId(removal.invitationId) ?: return
        if (membership.status == GroupMembershipStatusDto.REMOVED.name) return
        groupMembershipDao.updateStatus(
            membershipId = membership.membershipId,
            expectedStatus = membership.status,
            newStatus = GroupMembershipStatusMapper.transition(
                membership.status,
                GroupMembershipEventDto.REMOVE
            ).name,
            updatedAt = removal.removedAtEpochMilliseconds
        )
    }
}
