package com.cbgm.sparrow.feature.conversationorchestration.membership.data.datasource

import com.cbgm.sparrow.data.database.dao.ChatDao
import com.cbgm.sparrow.data.database.dao.GroupVerificationDao
import com.cbgm.sparrow.feature.conversationorchestration.membership.data.mapper.GroupSystemMessageMapper

/** Local conversation cleanup after the local member left or deleted a group. */
internal class GroupLocalCleanupDataSource(
    private val chatDao: ChatDao,
    private val groupVerificationDao: GroupVerificationDao
) {
    suspend fun endMembership(
        groupId: String,
        referenceId: String,
        epoch: Int,
        endedAtEpochMilliseconds: Long
    ) {
        val message =
            GroupSystemMessageMapper.localMembershipLeft(
                conversationId = groupId,
                invitationId = referenceId,
                epoch = epoch,
                createdAtEpochMilliseconds = endedAtEpochMilliseconds
            )
        chatDao.applyLocalGroupRemoval(message.message, message.text)
        groupVerificationDao.deleteByGroupId(groupId)
    }

    suspend fun deleteConversationHistory(groupId: String, deletedAtEpochMilliseconds: Long) {
        val marker =
            GroupSystemMessageMapper.localConversationDeletedMarker(
                conversationId = groupId,
                createdAtEpochMilliseconds = deletedAtEpochMilliseconds
            )
        chatDao.hideGroupConversation(marker.message, marker.text)
        groupVerificationDao.deleteByGroupId(groupId)
    }
}
