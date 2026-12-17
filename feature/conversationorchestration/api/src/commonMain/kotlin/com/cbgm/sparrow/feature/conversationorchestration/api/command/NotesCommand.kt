package com.cbgm.sparrow.feature.conversationorchestration.api.command

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart

/** The notes chat: messages to yourself, kept only on this phone and never sent. */
sealed interface NotesCommand : ConversationCommand {
    /** Creates the notes chat when it does not exist yet. */
    data object OpenNotes : NotesCommand

    /** [conversationName] is the notes chat's name in the user's language, shown with its attachments. */
    data class SaveNote(
        val parts: List<MessagePart>,
        val conversationName: String,
        val replyToMessageId: String? = null
    ) : NotesCommand

    data class EditNote(
        val messageId: String,
        val text: String
    ) : NotesCommand

    data class DeleteNote(
        val messageId: String
    ) : NotesCommand
}
