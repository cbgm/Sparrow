package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.Poll
import com.cbgm.sparrow.core.base.messagepart.domain.model.PollPolicy
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.usecase.GetMessagePartsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.PollHolder
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.PinnedGroupPollRepository

/** Loads one poll part of a group message, or of the group's pin when only the pin holds it ([PollHolder]). */
class FindGroupPollUseCase(
    private val getMessageParts: GetMessagePartsUseCase,
    private val pinnedGroupPollRepository: PinnedGroupPollRepository
) {
    suspend operator fun invoke(holder: PollHolder, pollId: String): Result<Poll> =
        safeSuspendCall(logFailure = false) {
            require(pollId.isNotBlank()) { "Poll ID must not be blank" }
            when (holder) {
                is PollHolder.Message ->
                    getMessageParts(holder.messageId)
                        .getOrThrow()
                        .mapNotNull { it as? Poll }
                        .singleOrNull { poll -> poll.id == pollId }
                is PollHolder.Pin ->
                    pinnedGroupPollRepository.findPoll(holder.groupId, holder.messageId, pollId).getOrThrow()
            } ?: error("Poll was not found")
        }

    /**
     * The poll as it is once closed at [closedAtEpochMilliseconds] ([PollPolicy.close]); nothing is saved. A poll
     * that is closed already fails here, before the close is sent.
     */
    suspend fun closing(holder: PollHolder, pollId: String, closedAtEpochMilliseconds: Long): Result<Poll> =
        safeSuspendCall(logFailure = false) {
            PollPolicy.close(invoke(holder, pollId).getOrThrow(), closedAtEpochMilliseconds)
        }
}
