package com.cbgm.sparrow.feature.membership.data.datasource
import com.cbgm.sparrow.data.database.dao.GroupMembershipDao
import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipEventDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipStatusMapper
import com.cbgm.sparrow.feature.membership.domain.model.GroupConversationDeletion

/** Validates and records deletion in Membership's OWN table. Chats cleanup is orchestrated separately. */
internal class GroupIncomingDeletionDataSource(
    private val groupMembershipDao: GroupMembershipDao,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource,
    private val securityStore: GroupSecurityStoreDataSource,
    private val groupKeyLocalDataSource: GroupKeyLocalDataSource
) {
    suspend fun authorize(
        deletion: GroupConversationDeletion,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray
    ) {
        requireMembership(deletion, ownerContactId)
        groupMembershipPacketDataSource.verifyConversationDeleted(deletion, ownerSigningPublicKey).getOrThrow()
    }

    suspend fun complete(deletion: GroupConversationDeletion, ownerContactId: String) {
        val membership = requireMembership(deletion, ownerContactId)
        // The key and Membership security state are owned here, never by the Chats port.
        groupKeyLocalDataSource.deleteGroup(deletion.groupId)
        securityStore.deleteGroup(deletion.groupId)
        if (membership.status == GroupMembershipStatusDto.GROUP_DELETED.name) return
        val updated = groupMembershipDao.updateStatus(
            membershipId = membership.membershipId,
            expectedStatus = membership.status,
            newStatus = GroupMembershipStatusMapper.transition(
                membership.status,
                GroupMembershipEventDto.GROUP_DELETED
            ).name,
            updatedAt = deletion.deletedAtEpochMilliseconds
        )
        check(updated == 1) { "Group membership changed while deletion was applied" }
    }

    private suspend fun requireMembership(
        deletion: GroupConversationDeletion,
        ownerContactId: String
    ): GroupMembershipEntity {
        val membership = groupMembershipDao.findBySourceInvitationId(deletion.invitationId)
            ?: error("Deleted group membership was not found")
        check(membership.groupId == deletion.groupId) { "Group deletion references the wrong group" }
        check(membership.contactId == ownerContactId) {
            "Group deletion came from a contact that is not the group owner"
        }
        check(membership.challenge.contentEquals(deletion.challenge)) {
            "Group deletion membership challenge does not match"
        }
        check(deletion.deletedAtEpochMilliseconds >= membership.createdAtEpochMilliseconds) {
            "Group deletion predates the membership attempt"
        }
        return membership
    }
}
