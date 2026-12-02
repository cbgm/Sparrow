package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.PollHolder
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.GroupMessageRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.PinnedGroupPollRepository

/**
 * Where the poll a local vote or close targets is stored: in its group message, or, when this device never received the
 * message (it joined after the poll was pinned), in the group's pin. Polls only live in user messages.
 */
class FindGroupPollHolderUseCase(
    private val messageRepository: GroupMessageRepository,
    private val pinnedGroupPollRepository: PinnedGroupPollRepository
) {
    suspend operator fun invoke(groupId: String, messageId: String): Result<PollHolder> =
        safeSuspendCall(logFailure = false) {
            require(messageId.isNotBlank()) { "Message ID must not be blank" }
            val message = messageRepository.find(messageId).getOrThrow()
            if (message == null) {
                pinnedGroupPollRepository.findHolder(groupId, messageId).getOrThrow() ?: error("Message was not found")
            } else {
                check(message.conversationId == groupId) { "Message does not belong to this group" }
                check(message.isGroupUserMessage) { "Poll target is not a user message" }
                PollHolder.Message(message)
            }
        }

    /** The group's pin when it holds message [messageId], for an operation whose message never reached this device. */
    suspend fun pinned(groupId: String, messageId: String): Result<PollHolder.Pin?> =
        pinnedGroupPollRepository.findHolder(groupId, messageId)
}
