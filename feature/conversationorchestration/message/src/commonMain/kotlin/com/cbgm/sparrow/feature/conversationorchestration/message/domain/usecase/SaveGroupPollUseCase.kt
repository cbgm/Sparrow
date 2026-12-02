package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.Poll
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.PollHolder
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.PinnedGroupPollRepository

/** Stores a changed poll (a vote, a close) where [PollHolder] keeps it: in its message, or in the group's pin. */
class SaveGroupPollUseCase(
    private val attachmentRepository: MessageAttachmentOperationsRepository,
    private val pinnedGroupPollRepository: PinnedGroupPollRepository
) {
    suspend operator fun invoke(holder: PollHolder, poll: Poll): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            when (holder) {
                is PollHolder.Message -> attachmentRepository.updateMessagePart(holder.messageId, poll).getOrThrow()
                is PollHolder.Pin ->
                    check(pinnedGroupPollRepository.savePoll(holder.groupId, holder.messageId, poll).getOrThrow()) {
                        "The pinned message changed while the poll was saved"
                    }
            }
        }
}
