package com.cbgm.sparrow.feature.chats.domain.usecase.notes

import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveMessageAttachmentPartsUseCase
import com.cbgm.sparrow.feature.chats.domain.model.MessageHistoryCursor
import com.cbgm.sparrow.feature.chats.domain.model.notes.NotesChat
import com.cbgm.sparrow.feature.chats.domain.repository.direct.DirectConversationReadRepository
import kotlinx.coroutines.flow.Flow

/** The notes chat with its notes and their attachments; null until it exists. */
class ObserveNotesUseCase(
    private val conversationRepository: DirectConversationReadRepository,
    private val observeMessageAttachmentParts: ObserveMessageAttachmentPartsUseCase
) {
    operator fun invoke(oldestCursor: MessageHistoryCursor? = null): Flow<NotesChat?> =
        conversationRepository.observeNotes(observeMessageAttachmentParts::invoke, oldestCursor)
}
