package com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.entity.GroupPinEntity
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.datasource.GroupPinDataSource
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.mapper.completePinnedContent
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.mapper.lacksPinnedContent
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.mapper.toGroupPinEntity
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.mapper.toGroupPinState
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupPinState
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupPinRepository
import com.cbgm.sparrow.protocol.attachment.MessagePartContentSource
import com.cbgm.sparrow.protocol.message.GroupMessageContent
import com.cbgm.sparrow.protocol.message.GroupMessageContentCodec

internal class GroupPinRepositoryImpl(
    private val dataSource: GroupPinDataSource,
    private val groupMessageContentCodec: GroupMessageContentCodec,
    private val messagePartContentSource: MessagePartContentSource
) : GroupPinRepository {
    override suspend fun find(groupId: String): Result<GroupPinState?> =
        safeSuspendCall { dataSource.get(groupId)?.toGroupPinState(groupMessageContentCodec) }

    override suspend fun saveIfVersion(pin: GroupPinState, expectedChangedAtEpochMilliseconds: Long): Result<Boolean> =
        safeSuspendCall {
            dataSource.saveIfVersion(pin.toGroupPinEntity(groupMessageContentCodec), expectedChangedAtEpochMilliseconds)
        }

    override suspend fun markPublished(groupId: String, changedAtEpochMilliseconds: Long): Result<Unit> =
        safeSuspendCall { dataSource.markPublished(groupId, changedAtEpochMilliseconds) }

    override suspend fun findPublishPendingGroupIds(): Result<List<String>> =
        safeSuspendCall { dataSource.findPublishPendingGroupIds() }

    override suspend fun findGroupIdsWithIncompleteParts(): Result<List<String>> =
        safeSuspendCall {
            dataSource.findPinned()
                .filter { entity -> entity.decodedContent()?.parts.orEmpty().any { part -> part.lacksPinnedContent() } }
                .map(GroupPinEntity::groupId)
        }

    override suspend fun completeParts(groupId: String): Result<Boolean> =
        safeSuspendCall {
            val entity = dataSource.get(groupId) ?: return@safeSuspendCall false
            val messageId = entity.messageId ?: return@safeSuspendCall false
            val content = entity.decodedContent() ?: return@safeSuspendCall false
            val completed = completePinnedContent(content, messageId, messagePartContentSource)
            if (completed.parts.count { part -> part.lacksPinnedContent() } >= content.parts.count { part -> part.lacksPinnedContent() }) {
                return@safeSuspendCall false
            }
            dataSource.saveIfVersion(
                entity.copy(messageContent = groupMessageContentCodec.encode(completed), publishPending = true),
                entity.changedAtEpochMilliseconds
            )
        }

    private fun GroupPinEntity.decodedContent(): GroupMessageContent? = messageContent?.let(groupMessageContentCodec::decode)

    override suspend fun deleteLocal(groupId: String): Result<Unit> =
        safeSuspendCall { dataSource.delete(groupId) }
}
