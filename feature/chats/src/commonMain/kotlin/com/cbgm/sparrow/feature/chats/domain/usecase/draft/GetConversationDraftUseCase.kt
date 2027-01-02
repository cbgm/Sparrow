package com.cbgm.sparrow.feature.chats.domain.usecase.draft

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.chats.domain.model.draft.RestoredConversationDraft
import com.cbgm.sparrow.feature.chats.domain.repository.draft.ConversationDraftRepository
import com.cbgm.sparrow.feature.media.domain.model.MediaSelection
import com.cbgm.sparrow.feature.media.domain.model.VisualMediaSelection
import com.cbgm.sparrow.feature.media.domain.usecase.MediaSelectionFileExistsUseCase

/**
 * Opens a conversation's draft again. An attachment whose private copy is gone (app storage cleared) is left out of
 * the draft for good and counted, so the chat can say so; a missing preview only drops the preview.
 */
class GetConversationDraftUseCase(
    private val drafts: ConversationDraftRepository,
    private val mediaSelectionFileExists: MediaSelectionFileExistsUseCase
) {
    suspend operator fun invoke(conversationId: String): Result<RestoredConversationDraft?> =
        safeSuspendCall(logFailure = false) {
            val draft = drafts.find(conversationId).getOrThrow() ?: return@safeSuspendCall null
            val available = draft.media.mapNotNull { item -> item.availableOrNull() }
            val restored = draft.copy(media = available)
            if (restored != draft) {
                if (restored.isEmpty) drafts.delete(conversationId).getOrThrow() else drafts.save(restored).getOrThrow()
            }
            RestoredConversationDraft(
                draft = restored,
                missingAttachmentCount = draft.media.size - available.size
            )
        }

    private suspend fun MediaSelection.availableOrNull(): MediaSelection? {
        if (!mediaSelectionFileExists(localFilePath).getOrDefault(false)) return null
        val visual = this as? VisualMediaSelection ?: return this
        val thumbnail = visual.thumbnailFilePath ?: return this
        return if (mediaSelectionFileExists(thumbnail).getOrDefault(false)) this else visual.copy(thumbnailFilePath = null)
    }
}
