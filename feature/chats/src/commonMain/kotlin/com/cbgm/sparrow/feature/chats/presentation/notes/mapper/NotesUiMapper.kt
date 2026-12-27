package com.cbgm.sparrow.feature.chats.presentation.notes.mapper

import com.cbgm.sparrow.feature.chats.domain.model.direct.DirectMessage
import com.cbgm.sparrow.feature.chats.domain.model.notes.NotesChat
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageReplyUi
import com.cbgm.sparrow.feature.chats.presentation.direct.mapper.toDirectReplyPreview
import com.cbgm.sparrow.feature.chats.presentation.direct.mapper.toMessageBubbleUi
import com.cbgm.sparrow.feature.chats.presentation.notes.model.NotesUiState

/** Notes are own messages; they get no safety warnings and quote no one else. */
internal fun NotesChat?.toNotesUiState(isLoaded: Boolean): NotesUiState {
    val notes = this?.notes.orEmpty()
    val notesById = notes.associateBy(DirectMessage::id)
    return NotesUiState(
        messages =
            notes.asReversed().map { note ->
                note.toMessageBubbleUi(
                    safetyAssessments = emptyMap(),
                    reply = note.replyToMessageId.toDirectReplyPreview(notesById, contactName = "")
                )
            },
        isLoading = !isLoaded
    )
}

internal fun String?.toNotesReplyPreview(notes: NotesChat?): MessageReplyUi? =
    toDirectReplyPreview(notes?.notes.orEmpty().associateBy(DirectMessage::id), contactName = "")
