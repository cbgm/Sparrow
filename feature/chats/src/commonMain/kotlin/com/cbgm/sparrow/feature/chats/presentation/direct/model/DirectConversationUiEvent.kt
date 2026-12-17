package com.cbgm.sparrow.feature.chats.presentation.direct.model

import com.cbgm.sparrow.feature.attachments.domain.model.CurrentLocation
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import com.cbgm.sparrow.feature.conversationorchestration.api.command.ForwardTarget
import com.cbgm.sparrow.feature.media.presentation.model.MediaSelectionUi
import com.cbgm.sparrow.feature.safety.presentation.details.model.MessageSafetyWarningUi
import org.jetbrains.compose.resources.StringResource

sealed interface DirectConversationUiEvent {
    data class MessageTextChanged(
        val text: String
    ) : DirectConversationUiEvent

    data object SendClicked : DirectConversationUiEvent

    data object VoiceSendClicked : DirectConversationUiEvent

    data object LoadOlderMessages : DirectConversationUiEvent

    data class MessageHistoryTargetRequested(
        val messageId: String
    ) : DirectConversationUiEvent

    data class ReplyToMessage(
        val messageId: String
    ) : DirectConversationUiEvent

    data object CancelReply : DirectConversationUiEvent

    data class EditMessage(
        val messageId: String
    ) : DirectConversationUiEvent

    data object CancelEdit : DirectConversationUiEvent

    data class MessageContextRequested(
        val messageId: String
    ) : DirectConversationUiEvent

    data object MessageContextDismissed : DirectConversationUiEvent

    data class MessageReactionSelected(
        val messageId: String,
        val emoji: String
    ) : DirectConversationUiEvent

    data class DeleteMessage(
        val messageId: String
    ) : DirectConversationUiEvent

    data class ForwardMessage(
        val messageId: String,
        val target: ForwardTarget
    ) : DirectConversationUiEvent

    data class MediaSelected(
        val media: List<MediaSelectionUi>
    ) : DirectConversationUiEvent

    data class OpenFilePicker(
        val sessionId: String
    ) : DirectConversationUiEvent

    data object LocationCaptureStarted : DirectConversationUiEvent

    data class ShareCurrentLocation(
        val location: CurrentLocation
    ) : DirectConversationUiEvent

    data class LocationCaptureFailed(
        val message: String
    ) : DirectConversationUiEvent

    data class ShareContact(
        val contact: SharedContact
    ) : DirectConversationUiEvent

    data class AddSharedContact(
        val contact: SharedContact
    ) : DirectConversationUiEvent

    data class AttachmentError(
        val text: StringResource
    ) : DirectConversationUiEvent

    data object HeaderClicked : DirectConversationUiEvent

    data object SearchClicked : DirectConversationUiEvent

    data class RetryMessage(
        val messageId: String
    ) : DirectConversationUiEvent

    data class SafetyWarningClicked(
        val messageId: String,
        val warning: MessageSafetyWarningUi
    ) : DirectConversationUiEvent

    data object VerifyIdentityClicked : DirectConversationUiEvent

    data object ShareIdentityClicked : DirectConversationUiEvent

    data object ImportIdentityClicked : DirectConversationUiEvent

    /** The phone book editor closed: its numbers are read again. */
    data object PhoneBookEdited : DirectConversationUiEvent

    /** Puts the contact's new number into its phone book entry (Sparrow may write the phone book). */
    data class UpdatePhoneBookClicked(
        val phoneNumber: String
    ) : DirectConversationUiEvent

    data object BackClicked : DirectConversationUiEvent
}
