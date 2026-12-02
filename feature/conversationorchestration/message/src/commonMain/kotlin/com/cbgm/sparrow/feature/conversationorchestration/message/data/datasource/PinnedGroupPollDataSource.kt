package com.cbgm.sparrow.feature.conversationorchestration.message.data.datasource

import com.cbgm.sparrow.data.database.dao.GroupPinDao
import com.cbgm.sparrow.data.database.entity.GroupPinEntity

internal class PinnedGroupPollDataSource(
    private val groupPinDao: GroupPinDao
) {
    suspend fun get(groupId: String): GroupPinEntity? = groupPinDao.get(groupId)

    /** Replaces the pinned message content only while [changedAtEpochMilliseconds] is still the stored pin version. */
    suspend fun replaceContentIfVersion(
        groupId: String,
        messageId: String,
        changedAtEpochMilliseconds: Long,
        messageContent: String
    ): Boolean = groupPinDao.replaceMessageContentIfVersion(groupId, messageId, changedAtEpochMilliseconds, messageContent) > 0
}
