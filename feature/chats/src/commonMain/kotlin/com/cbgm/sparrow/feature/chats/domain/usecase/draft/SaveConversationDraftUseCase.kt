package com.cbgm.sparrow.feature.chats.domain.usecase.draft

import com.cbgm.sparrow.feature.chats.domain.model.draft.ConversationDraft
import com.cbgm.sparrow.feature.chats.domain.repository.draft.ConversationDraftRepository

/** Keeps what the composer holds; an empty composer removes the draft. The attachment copies stay either way. */
class SaveConversationDraftUseCase(
    private val drafts: ConversationDraftRepository
) {
    suspend operator fun invoke(draft: ConversationDraft): Result<Unit> =
        if (draft.isEmpty) drafts.delete(draft.conversationId) else drafts.save(draft)
}
