package com.cbgm.sparrow.feature.chats.domain.usecase.draft

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.chats.domain.repository.draft.ConversationDraftRepository
import com.cbgm.sparrow.feature.media.domain.model.VisualMediaSelection
import com.cbgm.sparrow.feature.media.domain.usecase.DeleteMediaSelectionFileUseCase
import com.cbgm.sparrow.feature.polls.domain.usecase.DeletePollDraftUseCase

/** Removes a conversation's drafts (text and poll) together with their copies: the chat was deleted or left. */
class DeleteConversationDraftUseCase(
    private val drafts: ConversationDraftRepository,
    private val deleteMediaSelectionFile: DeleteMediaSelectionFileUseCase,
    private val deletePollDraft: DeletePollDraftUseCase
) {
    private val logger = SparrowLog.withTag("DeleteConversationDraftUseCase")

    suspend operator fun invoke(conversationId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            deletePollDraft(conversationId).getOrThrow()
            val draft = drafts.find(conversationId).getOrThrow()
            drafts.discard(conversationId).getOrThrow()
            if (draft == null) return@safeSuspendCall
            val paths =
                draft.media.flatMap { item ->
                    listOfNotNull(item.localFilePath, (item as? VisualMediaSelection)?.thumbnailFilePath)
                }
            for (path in paths.distinct()) {
                // A copy that stays behind is removed by the startup clean-up a week later.
                deleteMediaSelectionFile(path).onFailure { logger.error(it) { "Could not delete a draft attachment" } }
            }
        }
}
