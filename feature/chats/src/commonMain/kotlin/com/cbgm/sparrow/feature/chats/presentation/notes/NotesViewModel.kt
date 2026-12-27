package com.cbgm.sparrow.feature.chats.presentation.notes

import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.attachments.presentation.mapper.toMessagePart
import com.cbgm.sparrow.feature.chats.domain.model.LocationShareEvent
import com.cbgm.sparrow.feature.chats.domain.model.MessageComposerPolicy
import com.cbgm.sparrow.feature.chats.domain.usecase.notes.ObserveNotesUseCase
import com.cbgm.sparrow.feature.chats.presentation.common.composer.mapper.toComposerAvailabilityUi
import com.cbgm.sparrow.feature.chats.presentation.common.composer.model.IndicatorUiState
import com.cbgm.sparrow.feature.chats.presentation.common.composer.model.MessageComposerUiState
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationComposerController
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationErrors
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationHistoryController
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationMediaController
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationVoiceController
import com.cbgm.sparrow.feature.chats.presentation.common.controller.SharedContactController
import com.cbgm.sparrow.feature.chats.presentation.common.controller.failureText
import com.cbgm.sparrow.feature.chats.presentation.common.history.mapper.textOrNull
import com.cbgm.sparrow.feature.chats.presentation.common.history.mapper.withCopyText
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageBubbleUi
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageContextUiState
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageHistoryUiState
import com.cbgm.sparrow.feature.chats.presentation.notes.mapper.toNotesReplyPreview
import com.cbgm.sparrow.feature.chats.presentation.notes.mapper.toNotesUiState
import com.cbgm.sparrow.feature.chats.presentation.notes.model.NotesUiEvent
import com.cbgm.sparrow.feature.chats.presentation.notes.model.NotesUiState
import com.cbgm.sparrow.feature.conversationorchestration.api.ConversationOrchestrator
import com.cbgm.sparrow.feature.conversationorchestration.api.awaitResult
import com.cbgm.sparrow.feature.conversationorchestration.api.command.ForwardMessage
import com.cbgm.sparrow.feature.conversationorchestration.api.command.ForwardTarget
import com.cbgm.sparrow.feature.conversationorchestration.api.command.NotesCommand
import com.cbgm.sparrow.feature.conversationorchestration.api.model.NotesConversation
import com.cbgm.sparrow.feature.media.presentation.model.MediaSelectionUi
import com.cbgm.sparrow.feature.voice.domain.usecase.ObserveVoiceMessageTranscriptUseCase
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_chats_draft_attachment_missing
import com.cbgm.sparrow.resources.feature_chats_draft_attachments_missing
import com.cbgm.sparrow.resources.feature_chats_error_attach_failed
import com.cbgm.sparrow.resources.feature_chats_error_contact_add_failed
import com.cbgm.sparrow.resources.feature_chats_error_delete_failed
import com.cbgm.sparrow.resources.feature_chats_error_edit_failed
import com.cbgm.sparrow.resources.feature_chats_error_forward_failed
import com.cbgm.sparrow.resources.feature_chats_error_location_unavailable
import com.cbgm.sparrow.resources.feature_chats_error_media_prepare_failed
import com.cbgm.sparrow.resources.feature_chats_error_voice_not_ready
import com.cbgm.sparrow.resources.feature_chats_share_item_skipped
import com.cbgm.sparrow.resources.feature_chats_share_items_skipped
import com.cbgm.sparrow.resources.feature_notes_save_failed
import com.cbgm.sparrow.resources.feature_notes_title
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * The chat with yourself. Notes are saved on this phone only (orchestration's notes commands): nothing is sent, so
 * there is no delivery, security, typing or read state. Text, pictures, files, voice, location and contacts can be
 * noted; notes can be answered, edited, deleted and forwarded to other chats.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModel(
    observeNotes: ObserveNotesUseCase,
    private val orchestrator: ConversationOrchestrator,
    private val historyController: ConversationHistoryController,
    private val composerController: ConversationComposerController,
    private val mediaController: ConversationMediaController,
    private val voiceController: ConversationVoiceController,
    private val sharedContactController: SharedContactController,
    observeVoiceMessageTranscript: ObserveVoiceMessageTranscriptUseCase
) : BaseViewModel() {
    private val conversationId = NotesConversation.ID
    private val logger = SparrowLog.withTag("NotesViewModel")
    private val errors = ConversationErrors("NotesViewModel", viewModelScope)
    private val contextMessageId = MutableStateFlow<String?>(null)

    private val notes =
        historyController.cursor.flatMapLatest { cursor ->
            observeNotes(cursor).onEach { historyController.markObserved(cursor) }
        }.shareIn(scope = viewModelScope, started = SharingStarted.Eagerly, replay = 1)

    val uiState: StateFlow<NotesUiState> =
        notes.map { chat -> chat.toNotesUiState(isLoaded = true) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), NotesUiState())

    val composerState: StateFlow<MessageComposerUiState> =
        combine(notes, composerController.draft, composerController.runtime) { chat, draft, runtime ->
            val availability =
                MessageComposerPolicy.resolve(
                    isInputAllowed = true,
                    isSendAllowed = true,
                    isSending = runtime.isSending,
                    isEditing = draft.editingMessageId != null,
                    selectedAttachmentCount = runtime.media.size,
                    locationShareState = runtime.locationShareState
                )
            MessageComposerUiState(
                messageText = draft.text,
                replyTo = draft.replyToMessageId.toNotesReplyPreview(chat),
                editingMessageId = draft.editingMessageId,
                selectedMedia = runtime.media,
                isSending = runtime.isSending,
                isLocationInProgress = runtime.locationShareState.isInProgress,
                availability = availability.toComposerAvailabilityUi()
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), MessageComposerUiState())

    val contextState: StateFlow<MessageContextUiState<MessageBubbleUi>> =
        combine(uiState, contextMessageId) { state, selectedMessageId ->
            val message = state.messages.firstOrNull { it.id == selectedMessageId }
            MessageContextUiState(message = message, canEdit = message?.canEdit == true)
        }.withCopyText(observeVoiceMessageTranscript).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), MessageContextUiState())

    /** Nobody types in notes but you. */
    val indicatorState: StateFlow<IndicatorUiState> = MutableStateFlow(IndicatorUiState())

    val historyState: StateFlow<MessageHistoryUiState>
        get() = historyController.historyState

    init {
        // The chat exists before its draft is kept or the first note is saved.
        viewModelScope.launch {
            orchestrator.awaitResult(NotesCommand.OpenNotes)
                .onFailure { logger.error(it) { "Could not open notes" } }
        }
        composerController.bind(conversationId, viewModelScope, ::informMissingDraftAttachments, ::informSkippedSharedItems)
        historyController.bind(viewModelScope, conversationId)
    }

    fun onUiEvent(event: NotesUiEvent) {
        when (event) {
            is NotesUiEvent.MessageTextChanged -> {
                composerController.textChanged(event.text)
                errors.clear()
            }
            NotesUiEvent.SendClicked -> sendCurrentNote()
            NotesUiEvent.VoiceSendClicked -> sendVoiceNote()
            NotesUiEvent.LoadOlderMessages -> historyController.loadOlder { logger.error(it) { "Could not load older notes" } }
            is NotesUiEvent.MessageHistoryTargetRequested ->
                historyController.requestTarget(event.messageId) { logger.error(it) { "History target could not be found" } }
            is NotesUiEvent.ReplyToMessage -> composerController.reply(event.messageId)
            NotesUiEvent.CancelReply -> composerController.clearReply()
            is NotesUiEvent.EditMessage -> startEdit(event.messageId)
            NotesUiEvent.CancelEdit -> composerController.finishEdit()
            is NotesUiEvent.MessageContextRequested -> contextMessageId.value = event.messageId
            NotesUiEvent.MessageContextDismissed -> contextMessageId.value = null
            is NotesUiEvent.DeleteMessage ->
                executeAction(Res.string.feature_chats_error_delete_failed) {
                    orchestrator.awaitResult(NotesCommand.DeleteNote(event.messageId))
                }
            is NotesUiEvent.ForwardMessage -> forward(event.messageId, event.target)
            is NotesUiEvent.MediaSelected ->
                mediaController.select(event.media)
                    .onSuccess { errors.clear() }
                    .onFailure { errors.report(Res.string.feature_chats_error_attach_failed, it) }
            is NotesUiEvent.OpenFilePicker -> navigator.navigateTo(AppRoute.FilePicker(event.sessionId))
            NotesUiEvent.LocationCaptureStarted -> composerController.transitionLocation(LocationShareEvent.CAPTURE_STARTED)
            is NotesUiEvent.ShareCurrentLocation -> {
                composerController.transitionLocation(LocationShareEvent.LOCATION_CAPTURED)
                save(listOf(event.location.toMessagePart()), clearsComposer = false, isLocationShare = true)
            }
            is NotesUiEvent.LocationCaptureFailed -> {
                composerController.transitionLocation(LocationShareEvent.FAILED)
                logger.error { "Location capture failed: ${event.message}" }
                errors.report(Res.string.feature_chats_error_location_unavailable)
            }
            is NotesUiEvent.ShareContact -> save(listOf(event.contact.toMessagePart()), clearsComposer = false)
            is NotesUiEvent.AddSharedContact ->
                viewModelScope.launch {
                    sharedContactController.add(event.contact)
                        .onSuccess { errors.clear() }
                        .onFailure { errors.report(Res.string.feature_chats_error_contact_add_failed, it) }
                }
            is NotesUiEvent.AttachmentError -> errors.report(event.text)
            NotesUiEvent.SearchClicked -> navigator.navigateTo(AppRoute.MessageSearch(conversationId = conversationId))
            NotesUiEvent.BackClicked -> navigator.popBackStackTo(AppRoute.Main)
        }
    }

    private fun sendCurrentNote() {
        val editId = composerController.editingMessageId.value.takeIf(String::isNotBlank)
        if (editId != null) {
            val text = composerController.messageText.value.trim()
            if (text.isNotEmpty()) editNote(editId, text)
            return
        }
        composerController.prepareParts()
            .onSuccess { parts -> if (parts.isNotEmpty()) save(parts, clearsComposer = true) }
            .onFailure { errors.report(Res.string.feature_chats_error_media_prepare_failed, it) }
    }

    private fun sendVoiceNote() {
        viewModelScope.launch {
            voiceController.recordedPart()
                .onSuccess { part -> save(listOf(part), clearsComposer = false, clearsVoice = true) }
                .onFailure { errors.report(Res.string.feature_chats_error_voice_not_ready, it) }
        }
    }

    private fun save(
        parts: List<MessagePart>,
        clearsComposer: Boolean,
        clearsVoice: Boolean = false,
        isLocationShare: Boolean = false
    ) {
        if (!composerState.value.availability.isSendEnabled && !isLocationShare) return
        val replyTo = composerController.replyToMessageId.value.takeIf(String::isNotBlank)
        errors.clear()
        if (clearsVoice) voiceController.clearComposer()
        val savedMedia: List<MediaSelectionUi> =
            if (clearsComposer) {
                composerController.takeForSending()
            } else {
                composerController.clearReply()
                emptyList()
            }
        viewModelScope.launch {
            if (isLocationShare) composerController.transitionLocation(LocationShareEvent.SEND_STARTED)
            composerController.setSending(true)
            try {
                orchestrator.awaitResult(
                    NotesCommand.SaveNote(
                        parts = parts,
                        conversationName = getString(Res.string.feature_notes_title),
                        replyToMessageId = replyTo
                    )
                ).onFailure { errors.report(it.failureText(Res.string.feature_notes_save_failed), it) }
            } finally {
                mediaController.deleteLocalCopies(savedMedia)
                if (clearsVoice) voiceController.deleteSent(parts)
                composerController.setSending(false)
                if (isLocationShare) composerController.transitionLocation(LocationShareEvent.COMPLETED)
            }
        }
    }

    private fun startEdit(messageId: String) {
        val message = uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        if (!message.canEdit) return
        val text = message.textOrNull()?.takeIf(String::isNotBlank) ?: return
        composerController.edit(messageId, text)
        errors.clear()
    }

    private fun editNote(messageId: String, text: String) {
        if (composerController.isSending.value) return
        viewModelScope.launch {
            errors.clear()
            composerController.setSending(true)
            try {
                orchestrator.awaitResult(NotesCommand.EditNote(messageId, text))
                    .onSuccess { composerController.finishEdit() }
                    .onFailure { errors.report(Res.string.feature_chats_error_edit_failed, it) }
            } finally {
                composerController.setSending(false)
            }
        }
    }

    private fun forward(messageId: String, target: ForwardTarget) {
        viewModelScope.launch {
            val note = notes.first()?.notes?.firstOrNull { it.id == messageId } ?: return@launch
            orchestrator.awaitResult(ForwardMessage(parts = note.parts, target = target))
                .onFailure { errors.report(Res.string.feature_chats_error_forward_failed, it) }
        }
    }

    private fun executeAction(failure: StringResource, action: suspend () -> Result<*>) {
        viewModelScope.launch { action().onFailure { errors.report(it.failureText(failure), it) } }
    }

    private fun informMissingDraftAttachments(count: Int) {
        if (count == 1) {
            errors.inform(Res.string.feature_chats_draft_attachment_missing)
        } else {
            errors.inform(Res.string.feature_chats_draft_attachments_missing, count)
        }
    }

    private fun informSkippedSharedItems(count: Int) {
        if (count == 1) {
            errors.inform(Res.string.feature_chats_share_item_skipped)
        } else {
            errors.inform(Res.string.feature_chats_share_items_skipped, count)
        }
    }

    /** Opened at a note (from search): the history is loaded back to it. */
    fun showMessage(messageId: String?) {
        historyController.ensureTargetMessageLoaded(
            messageId = messageId,
            ready = uiState.map { !it.isLoading },
            containsMessage = { uiState.value.messages.any { it.id == messageId } },
            onError = { logger.error(it) { "Could not load the note" } }
        )
    }

    /** The app goes to the background: the draft is saved at once, the process may end. */
    fun saveDraft() = composerController.saveNow()

    override fun onCleared() {
        composerController.leave()
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
