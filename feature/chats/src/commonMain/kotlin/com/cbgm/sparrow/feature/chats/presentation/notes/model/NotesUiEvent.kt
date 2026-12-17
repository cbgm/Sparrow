package com.cbgm.sparrow.feature.chats.presentation.notes.model

import com.cbgm.sparrow.feature.attachments.domain.model.CurrentLocation
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import com.cbgm.sparrow.feature.conversationorchestration.api.command.ForwardTarget
import com.cbgm.sparrow.feature.media.presentation.model.MediaSelectionUi
import org.jetbrains.compose.resources.StringResource

sealed interface NotesUiEvent {
    data class MessageTextChanged(
        val text: String
    ) : NotesUiEvent

    data object SendClicked : NotesUiEvent

    data object VoiceSendClicked : NotesUiEvent

    data object LoadOlderMessages : NotesUiEvent

    data class MessageHistoryTargetRequested(
        val messageId: String
    ) : NotesUiEvent

    data class ReplyToMessage(
        val messageId: String
    ) : NotesUiEvent

    data object CancelReply : NotesUiEvent

    data class EditMessage(
        val messageId: String
    ) : NotesUiEvent

    data object CancelEdit : NotesUiEvent

    data class MessageContextRequested(
        val messageId: String
    ) : NotesUiEvent

    data object MessageContextDismissed : NotesUiEvent

    data class DeleteMessage(
        val messageId: String
    ) : NotesUiEvent

    data class ForwardMessage(
        val messageId: String,
        val target: ForwardTarget
    ) : NotesUiEvent

    data class MediaSelected(
        val media: List<MediaSelectionUi>
    ) : NotesUiEvent

    data class OpenFilePicker(
        val sessionId: String
    ) : NotesUiEvent

    data object LocationCaptureStarted : NotesUiEvent

    data class ShareCurrentLocation(
        val location: CurrentLocation
    ) : NotesUiEvent

    data class LocationCaptureFailed(
        val message: String
    ) : NotesUiEvent

    data class ShareContact(
        val contact: SharedContact
    ) : NotesUiEvent

    data class AddSharedContact(
        val contact: SharedContact
    ) : NotesUiEvent

    data class AttachmentError(
        val text: StringResource
    ) : NotesUiEvent

    data object SearchClicked : NotesUiEvent

    data object BackClicked : NotesUiEvent
}
