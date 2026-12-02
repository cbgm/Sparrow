package com.cbgm.sparrow.feature.chats.presentation.direct

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import com.cbgm.sparrow.feature.chats.domain.model.LocationShareEvent
import com.cbgm.sparrow.feature.chats.domain.model.direct.DirectComposerState
import com.cbgm.sparrow.feature.chats.domain.model.direct.DirectMessage
import com.cbgm.sparrow.feature.chats.presentation.common.composer.model.MessageComposerUiState
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationComposerController
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationErrors
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationMediaController
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationVoiceController
import com.cbgm.sparrow.feature.chats.presentation.common.controller.SharedContactController
import com.cbgm.sparrow.feature.chats.presentation.common.controller.failureText
import com.cbgm.sparrow.feature.chats.presentation.common.controller.text
import com.cbgm.sparrow.feature.chats.presentation.common.history.mapper.textOrNull
import com.cbgm.sparrow.feature.chats.presentation.direct.model.DirectConversationUiState
import com.cbgm.sparrow.feature.conversationorchestration.api.ConversationOrchestrator
import com.cbgm.sparrow.feature.conversationorchestration.api.awaitResult
import com.cbgm.sparrow.feature.conversationorchestration.api.command.DirectConversationCommand
import com.cbgm.sparrow.feature.conversationorchestration.api.command.ForwardMessage
import com.cbgm.sparrow.feature.conversationorchestration.api.command.ForwardTarget
import com.cbgm.sparrow.feature.conversationorchestration.api.model.ConversationResult
import com.cbgm.sparrow.feature.media.presentation.model.MediaSelectionUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_chats_error_attach_failed
import com.cbgm.sparrow.resources.feature_chats_error_contact_add_failed
import com.cbgm.sparrow.resources.feature_chats_error_delete_failed
import com.cbgm.sparrow.resources.feature_chats_error_edit_failed
import com.cbgm.sparrow.resources.feature_chats_error_forward_failed
import com.cbgm.sparrow.resources.feature_chats_error_media_prepare_failed
import com.cbgm.sparrow.resources.feature_chats_error_needs_acceptance
import com.cbgm.sparrow.resources.feature_chats_error_queue_failed
import com.cbgm.sparrow.resources.feature_chats_error_reaction_failed
import com.cbgm.sparrow.resources.feature_chats_error_retry_failed
import com.cbgm.sparrow.resources.feature_chats_error_send_failed
import com.cbgm.sparrow.resources.feature_chats_error_voice_not_ready
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

class DirectConversationActionsController(
    private val orchestrator: ConversationOrchestrator,
    private val composerController: ConversationComposerController,
    private val mediaController: ConversationMediaController,
    private val voiceController: ConversationVoiceController,
    private val sharedContactController: SharedContactController
) {
    private lateinit var scope: CoroutineScope
    private lateinit var conversationState: StateFlow<DirectConversationUiState>
    private lateinit var composerState: StateFlow<MessageComposerUiState>
    private lateinit var indicatorController: DirectIndicatorController
    private lateinit var errors: ConversationErrors
    private lateinit var lookupForwardMessage: suspend (String) -> DirectMessage?
    private lateinit var conversationId: String
    private lateinit var contactId: String
    private val logger = SparrowLog.withTag("DirectConversationActionsController")

    private val messageText get() = composerController.messageText
    private val editingMessageId get() = composerController.editingMessageId
    private val replyToMessageId get() = composerController.replyToMessageId
    private val isSending get() = composerController.isSending

    internal fun bind(
        conversationId: String,
        contactId: String,
        scope: CoroutineScope,
        conversationState: StateFlow<DirectConversationUiState>,
        composerState: StateFlow<MessageComposerUiState>,
        indicatorController: DirectIndicatorController,
        errors: ConversationErrors,
        lookupForwardMessage: suspend (String) -> DirectMessage?
    ) {
        this.conversationId = conversationId
        this.contactId = contactId
        this.scope = scope
        this.conversationState = conversationState
        this.composerState = composerState
        this.indicatorController = indicatorController
        this.errors = errors
        this.lookupForwardMessage = lookupForwardMessage
    }

    fun markConversationRead() {
        scope.launch {
            orchestrator.awaitResult(DirectConversationCommand.MarkConversationRead(conversationId))
                .onFailure { logger.error(it) { "Could not mark direct conversation as read" } }
        }
    }

    fun forwardMessage(
        messageId: String,
        target: ForwardTarget
    ) {
        scope.launch {
            val message =
                lookupForwardMessage(messageId)
                    ?: return@launch

            orchestrator.awaitResult(ForwardMessage(parts = message.parts, target = target)).onFailure { error ->
                errors.report(Res.string.feature_chats_error_forward_failed, error)
            }
        }
    }

    fun onMessageTextChanged(value: String) {
        val directComposerState = conversationState.value.composerState
        if (!composerState.value.availability.isInputEnabled) return

        composerController.textChanged(value)
        errors.clear()
        indicatorController.onLocalTextChanged(
            value,
            sendsIndicators = directComposerState.sendsIndicators
        )
    }

    fun sendCurrentMessage() {
        val editId = editingMessageId.value.takeIf(String::isNotBlank)
        if (editId != null) {
            val text = messageText.value.trim()
            if (text.isNotEmpty()) editCurrentMessage(editId, text)
            return
        }
        composerController.prepareParts()
            .onSuccess { parts ->
                if (parts.isNotEmpty()) {
                    dispatchSend(
                        parts = parts,
                        clearsComposer = true
                    )
                }
            }
            .onFailure { errors.report(Res.string.feature_chats_error_media_prepare_failed, it) }
    }

    fun sendVoiceMessage() {
        scope.launch {
            voiceController.recordedPart()
                .onSuccess { part ->
                    dispatchSend(
                        parts = listOf(part),
                        clearsComposer = false,
                        clearsVoice = true
                    )
                }.onFailure { error ->
                    errors.report(Res.string.feature_chats_error_voice_not_ready, error)
                }
        }
    }

    fun shareCurrentLocation(part: MessagePart) {
        transitionLocationShare(LocationShareEvent.LOCATION_CAPTURED)
        sendAttachmentOnly(part, isLocationShare = true)
    }

    fun sendAttachmentOnly(
        part: MessagePart,
        isLocationShare: Boolean = false
    ) {
        dispatchSend(
            parts = listOf(part),
            clearsComposer = false,
            isLocationShare = isLocationShare
        )
    }

    private fun dispatchSend(
        parts: List<MessagePart>,
        clearsComposer: Boolean,
        clearsVoice: Boolean = false,
        isLocationShare: Boolean = false
    ) {
        val directComposerState = conversationState.value.composerState
        val sendAllowed =
            if (isLocationShare) {
                !conversationState.value.isLoading && directComposerState.isSendActionEnabled && !isSending.value
            } else {
                composerState.value.availability.isSendEnabled
            }

        if (!sendAllowed) {
            if (isLocationShare) transitionLocationShare(LocationShareEvent.FAILED)
            return
        }

        val replyTo = replyToMessageId.value.takeIf(String::isNotBlank)
        errors.clear()
        val sentMedia = clearForSending(clearsComposer, clearsVoice)
        scope.launch {
            if (isLocationShare) transitionLocationShare(LocationShareEvent.SEND_STARTED)
            composerController.setSending(true)
            try {
                orchestrator.awaitResult(
                    DirectConversationCommand.SendMessage(
                        contactId = contactId,
                        parts = parts,
                        replyToMessageId = replyTo,
                        conversationId = conversationId
                    )
                ).onSuccess { result ->
                    val authorizationFailure = (result as? ConversationResult.DirectMessageQueued)?.authorizationFailure
                    if (authorizationFailure != null) {
                        errors.report(
                            authorizationFailure.reason.text() ?: Res.string.feature_chats_error_needs_acceptance,
                            authorizationFailure.cause ?: IllegalStateException(authorizationFailure.message)
                        )
                    }
                }.onFailure { error ->
                    val fallbackMessage =
                        if (directComposerState == DirectComposerState.READY) {
                            Res.string.feature_chats_error_send_failed
                        } else {
                            Res.string.feature_chats_error_queue_failed
                        }
                    errors.report(error.failureText(fallbackMessage), error)
                }
            } finally {
                mediaController.deleteLocalCopies(sentMedia)
                if (clearsVoice) voiceController.deleteSent(parts)
                composerController.setSending(false)
                if (isLocationShare) transitionLocationShare(LocationShareEvent.COMPLETED)
            }
        }
    }

    fun addSharedContact(contact: SharedContact) {
        scope.launch {
            sharedContactController.add(contact)
                .onSuccess { errors.clear() }
                .onFailure { errors.report(Res.string.feature_chats_error_contact_add_failed, it) }
        }
    }

    fun updateMediaSelection(media: List<MediaSelectionUi>) {
        mediaController.select(media)
            .onSuccess { errors.clear() }
            .onFailure { errors.report(Res.string.feature_chats_error_attach_failed, it) }
    }

    /** What is sent leaves the composer right away, not only once it was sent; the media files it needs are returned. */
    private fun clearForSending(
        clearsComposer: Boolean,
        clearsVoice: Boolean
    ): List<MediaSelectionUi> {
        if (clearsVoice) voiceController.clearComposer()
        if (!clearsComposer) {
            clearReply()
            return emptyList()
        }
        indicatorController.stopLocalIndicator()
        return composerController.takeForSending()
    }

    /** What is sent leaves the composer right away, not only once it was sent; the media files it needs are returned. */
    private fun clearForSending(
        clearsComposer: Boolean,
        clearsVoice: Boolean
    ): List<MediaSelectionUi> {
        if (clearsVoice) voiceController.clearComposer()
        if (!clearsComposer) {
            clearReply()
            return emptyList()
        }
        indicatorController.stopLocalIndicator()
        return composerController.takeForSending()
    }

    private fun clearComposer() {
        composerController.clear()
        indicatorController.stopLocalIndicator()
    }

    fun startReply(messageId: String) {
        if (conversationState.value.messages.none { it.id == messageId }) return
        composerController.reply(messageId)
        errors.clear()
    }

    fun clearReply() = composerController.clearReply()

    fun startEdit(messageId: String) {
        val message = conversationState.value.messages.firstOrNull { it.id == messageId } ?: return
        if (!message.canEdit) return
        val text = message.textOrNull()?.takeIf(String::isNotBlank) ?: return
        composerController.edit(messageId, text)
        errors.clear()
    }

    fun cancelEdit() {
        composerController.cancelEdit()
        errors.clear()
    }

    private fun editCurrentMessage(messageId: String, text: String) {
        if (isSending.value) return
        scope.launch {
            errors.clear()
            composerController.setSending(true)
            try {
                orchestrator.awaitResult(DirectConversationCommand.EditMessage(conversationId, messageId, text))
                    .onSuccess { clearComposer() }
                    .onFailure { errors.report(Res.string.feature_chats_error_edit_failed, it) }
            } finally {
                composerController.setSending(false)
            }
        }
    }

    fun toggleReaction(messageId: String, emoji: String) =
        executeAction(Res.string.feature_chats_error_reaction_failed) {
            orchestrator.awaitResult(DirectConversationCommand.ToggleReaction(conversationId, messageId, emoji))
        }

    fun deleteMessage(messageId: String) = executeAction(Res.string.feature_chats_error_delete_failed) {
        orchestrator.awaitResult(DirectConversationCommand.DeleteMessage(conversationId, messageId))
    }

    fun retryFailedMessage(messageId: String) = executeAction(Res.string.feature_chats_error_retry_failed) {
        orchestrator.awaitResult(DirectConversationCommand.RetryMessage(messageId))
    }

    private fun executeAction(text: StringResource, action: suspend () -> Result<*>) {
        scope.launch {
            action().onFailure { errors.report(it.failureText(text), it) }
        }
    }

    fun transitionLocationShare(event: LocationShareEvent) =
        composerController.transitionLocation(event)
}
