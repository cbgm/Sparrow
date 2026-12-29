package com.cbgm.sparrow.feature.conversationorchestration.message.data.repository

import com.cbgm.sparrow.core.base.messagepart.data.mapper.toMessagePart
import com.cbgm.sparrow.core.base.messagepart.data.model.PollDto
import com.cbgm.sparrow.core.base.messagepart.data.model.PollOptionDto
import com.cbgm.sparrow.core.base.messagepart.domain.model.Poll
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.message.data.datasource.PinnedGroupPollDataSource
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.PollHolder
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.PinnedGroupPollRepository
import com.cbgm.sparrow.protocol.message.GroupMessageContentCodec

internal class PinnedGroupPollRepositoryImpl(
    private val dataSource: PinnedGroupPollDataSource,
    private val groupMessageContentCodec: GroupMessageContentCodec
) : PinnedGroupPollRepository {
    override suspend fun findHolder(groupId: String, messageId: String): Result<PollHolder.Pin?> =
        safeSuspendCall {
            dataSource.get(groupId)
                ?.takeIf { pin -> pin.messageId == messageId }
                ?.let { pin ->
                    PollHolder.Pin(
                        groupId = groupId,
                        messageId = messageId,
                        isMine = pin.isMine == true,
                        senderContactId = pin.senderContactId
                    )
                }
        }

    override suspend fun findPoll(groupId: String, messageId: String, pollId: String): Result<Poll?> =
        safeSuspendCall {
            val pin = dataSource.get(groupId)?.takeIf { entity -> entity.messageId == messageId }
            pin?.messageContent
                ?.let(groupMessageContentCodec::decode)
                ?.parts
                ?.mapNotNull { it as? PollDto }
                ?.firstOrNull { poll -> poll.id == pollId }
                ?.toMessagePart() as? Poll
        }

    override suspend fun savePoll(groupId: String, messageId: String, poll: Poll): Result<Boolean> =
        safeSuspendCall {
            val pin = dataSource.get(groupId)?.takeIf { entity -> entity.messageId == messageId } ?: return@safeSuspendCall false
            val content = groupMessageContentCodec.decode(requireNotNull(pin.messageContent))
            check(content.parts.any { part -> part is PollDto && part.id == poll.id }) { "Pinned poll was not found" }
            val updated =
                content.copy(
                    parts = content.parts.map { part -> if (part is PollDto && part.id == poll.id) part.withStateOf(poll) else part }
                )
            dataSource.replaceContentIfVersion(
                groupId = groupId,
                messageId = messageId,
                changedAtEpochMilliseconds = pin.changedAtEpochMilliseconds,
                messageContent = groupMessageContentCodec.encode(updated)
            )
        }
}

/** Votes and closing change; question, options and images (with their blob references) stay as pinned. */
private fun PollDto.withStateOf(poll: Poll): PollDto {
    val votersByOption = poll.options.associate { option -> option.id to option.voterIds }
    return copy(
        options = options.map { option -> PollOptionDto(option.id, option.text, votersByOption[option.id].orEmpty()) },
        closedAtEpochMilliseconds = poll.closedAtEpochMilliseconds
    )
}
