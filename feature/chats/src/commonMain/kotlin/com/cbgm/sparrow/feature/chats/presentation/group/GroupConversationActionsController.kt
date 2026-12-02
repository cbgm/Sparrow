package com.cbgm.sparrow.feature.chats.presentation.group

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import com.cbgm.sparrow.feature.chats.domain.model.LocationShareEvent
import com.cbgm.sparrow.feature.chats.domain.model.group.GroupMessage
import com.cbgm.sparrow.feature.chats.presentation.common.composer.model.MessageComposerUiState
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationComposerController
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationErrors
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationMediaController
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationVoiceController
import com.cbgm.sparrow.feature.chats.presentation.common.controller.SharedContactController
import com.cbgm.sparrow.feature.chats.presentation.common.controller.failureText
import com.cbgm.sparrow.feature.chats.presentation.common.history.mapper.textOrNull
import com.cbgm.sparrow.feature.chats.presentation.group.model.GroupConversationUiState
import com.cbgm.sparrow.feature.conversationorchestration.api.ConversationOrchestrator
import com.cbgm.sparrow.feature.conversationorchestration.api.awaitResult
import com.cbgm.sparrow.feature.conversationorchestration.api.command.ForwardMessage
import com.cbgm.sparrow.feature.conversationorchestration.api.command.ForwardTarget
import com.cbgm.sparrow.feature.conversationorchestration.api.command.GroupMessageCommand
import com.cbgm.sparrow.feature.media.presentation.model.MediaSelectionUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_chats_error_attach_failed
import com.cbgm.sparrow.resources.feature_chats_error_contact_add_failed
import com.cbgm.sparrow.resources.feature_chats_error_delete_failed
import com.cbgm.sparrow.resources.feature_chats_error_edit_failed
import com.cbgm.sparrow.resources.feature_chats_error_forward_failed
import com.cbgm.sparrow.resources.feature_chats_error_location_send_failed
import com.cbgm.sparrow.resources.feature_chats_error_media_prepare_failed
import com.cbgm.sparrow.resources.feature_chats_error_reaction_failed
import com.cbgm.sparrow.resources.feature_chats_error_retry_failed
import com.cbgm.sparrow.resources.feature_chats_error_send_failed
import com.cbgm.sparrow.resources.feature_chats_error_voice_not_ready
import com.cbgm.sparrow.resources.feature_chats_error_voice_send_failed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

class GroupConversationActionsController(
    private val orchestrator: ConversationOrchestrator,
    private val composerController: ConversationComposerController,
    private val mediaController: ConversationMediaController,
    private val voiceController: ConversationVoiceController,
    private val sharedContactController: SharedContactController
) {
    private lateinit var scope: CoroutineScope
    private lateinit var conversationState: StateFlow<GroupConversationUiState>
    private lateinit var composerState: StateFlow<MessageComposerUiState>
    private lateinit var indicatorController: GroupIndicatorController
    private lateinit var errors: ConversationErrors
    private lateinit var lookupForwardMessage: suspend (String) -> GroupMessage?
    private lateinit var groupId: String
    private val logger = SparrowLog.withTag("GroupConversationActionsController")

    private val messageText get() = composerController.messageText
    private val editingMessageId get() = composerController.editingMessageId
    private val replyToMessageId get() = composerController.replyToMessageId
    private val isSending get() = composerController.isSending

    internal fun bind(
        groupId: String,
        scope: CoroutineScope,
        conversationState: StateFlow<GroupConversationUiState>,
        composerState: StateFlow<MessageComposerUiState>,
        indicatorController: GroupIndicatorController,
        errors: ConversationErrors,
        lookupForwardMessage: suspend (String) -> GroupMessage?
    ) {
        this.groupId = groupId
        this.scope = scope
        this.conversationState = conversationState
        this.composerState = composerState
        this.indicatorController = indicatorController
        this.errors = errors
        this.lookupForwardMessage = lookupForwardMessage
    }

    fun markConversationRead() {
        scope.launch {
            orchestrator.awaitResult(GroupMessageCommand.MarkConversationRead(groupId)).onFailure {
                logger.error(it) { "Could not mark group conversation as read" }
            }
        }
    }

    fun forwardMessage(
        messageId: String,
        target: ForwardTarget
    ) {
        scope.launch {
            val message = lookupForwardMessage(messageId) ?: return@launch

            orchestrator.awaitResult(ForwardMessage(parts = message.parts, target = target)).onFailure { error ->
                errors.report(Res.string.feature_chats_error_forward_failed, error)
            }
        }
    }

    fun onMessageTextChanged(value: String) {
        if (!composerState.value.availability.isInputEnabled) return

        composerController.textChanged(value)
        errors.clear()
        indicatorController.onLocalTextChanged(
            value = value,
            sendsIndicators = conversationState.value.composerState.sendsIndicators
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
                        clearsComposer = true,
                        fallbackError = Res.string.feature_chats_error_send_failed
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
                        clearsVoice = true,
                        fallbackError = Res.string.feature_chats_error_voice_send_failed
                    )
                }.onFailure { error ->
                    errors.report(Res.string.feature_chats_error_voice_not_ready, error)
                }
        }
    }

    fun shareCurrentLocation(part: MessagePart) {
        transitionLocationShare(LocationShareEvent.LOCATION_CAPTURED)
        sendAttachmentOnly(
            part = part,
            fallbackError = Res.string.feature_chats_error_location_send_failed,
            isLocationShare = true
        )
    }

    fun sendAttachmentOnly(
        part: MessagePart,
        fallbackError: StringResource,
        isLocationShare: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        dispatchSend(
            parts = listOf(part),
            clearsComposer = false,
            fallbackError = fallbackError,
            isLocationShare = isLocationShare,
            onSuccess = onSuccess
        )
    }

    private fun dispatchSend(
        parts: List<MessagePart>,
        clearsComposer: Boolean,
        fallbackError: StringResource,
        clearsVoice: Boolean = false,
        isLocationShare: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        val sendAllowed =
            if (isLocationShare) {
                !conversationState.value.isLoading &&
                    conversationState.value.composerState.isSendActionEnabled &&
                    !isSending.value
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
                orchestrator.awaitResult(GroupMessageCommand.SendMessage(groupId, parts, replyTo))
                    .onSuccess { onSuccess() }
                    .onFailure { error -> errors.report(error.failureText(fallbackError), error) }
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
                orchestrator.awaitResult(GroupMessageCommand.EditMessage(groupId, messageId, text))
                    .onSuccess { clearComposer() }
                    .onFailure { errors.report(Res.string.feature_chats_error_edit_failed, it) }
            } finally {
                composerController.setSending(false)
            }
        }
    }

    fun toggleReaction(messageId: String, emoji: String) =
        executeAction(Res.string.feature_chats_error_reaction_failed) {
            orchestrator.awaitResult(GroupMessageCommand.ToggleReaction(groupId, messageId, emoji))
        }

    fun deleteMessage(messageId: String) = executeAction(Res.string.feature_chats_error_delete_failed) {
        orchestrator.awaitResult(GroupMessageCommand.DeleteMessage(groupId, messageId))
    }

    fun retryFailedMessage(messageId: String) = executeAction(Res.string.feature_chats_error_retry_failed) {
        orchestrator.awaitResult(GroupMessageCommand.RetryMessage(groupId, messageId))
    }

    private fun executeAction(text: StringResource, action: suspend () -> Result<*>) {
        scope.launch {
            action().onFailure { errors.report(it.failureText(text), it) }
        }
    }

    fun transitionLocationShare(event: LocationShareEvent) =
        composerController.transitionLocation(event)
}
