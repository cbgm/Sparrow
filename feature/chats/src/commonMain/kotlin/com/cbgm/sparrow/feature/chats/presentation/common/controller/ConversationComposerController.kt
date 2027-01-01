package com.cbgm.sparrow.feature.chats.presentation.common.controller

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessageAttachmentPolicy
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.base.messagepart.domain.model.Text
import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.attachments.presentation.mapper.toMessagePart
import com.cbgm.sparrow.feature.chats.domain.model.LocationShareEvent
import com.cbgm.sparrow.feature.chats.domain.model.LocationShareState
import com.cbgm.sparrow.feature.chats.domain.model.LocationShareStateMachine
import com.cbgm.sparrow.feature.chats.domain.model.draft.ConversationDraft
import com.cbgm.sparrow.feature.chats.domain.model.draft.RestoredConversationDraft
import com.cbgm.sparrow.feature.chats.domain.usecase.draft.GetConversationDraftUseCase
import com.cbgm.sparrow.feature.chats.domain.usecase.draft.SaveConversationDraftUseCase
import com.cbgm.sparrow.feature.media.presentation.mapper.toDomain
import com.cbgm.sparrow.feature.media.presentation.mapper.toUi
import com.cbgm.sparrow.feature.media.presentation.model.MediaSelectionUi
import com.cbgm.sparrow.feature.share.domain.model.SharedContent
import com.cbgm.sparrow.feature.share.domain.usecase.TakePendingShareUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * The text, reply and attachments of one conversation's composer. What is not sent is kept as the conversation's
 * draft: saved about a second after the last change and at once when the chat or the app is left, and opened again
 * with the chat. While a message is edited, the draft is parked and comes back afterwards.
 */
class ConversationComposerController(
    private val media: ConversationMediaController,
    private val getDraft: GetConversationDraftUseCase,
    private val saveDraft: SaveConversationDraftUseCase,
    private val takePendingShare: TakePendingShareUseCase,
    private val applicationScope: ApplicationCoroutineScope
) {
    private val logger = SparrowLog.withTag("ConversationComposerController")
    private var conversationId = ""
    private val _messageText = MutableStateFlow("")
    private val _replyToMessageId = MutableStateFlow("")
    private val _editingMessageId = MutableStateFlow("")
    private val _isSending = MutableStateFlow(false)
    private val _locationShareState = MutableStateFlow(LocationShareState.IDLE)
    val messageText: StateFlow<String> = _messageText.asStateFlow()
    val replyToMessageId: StateFlow<String> = _replyToMessageId.asStateFlow()
    val editingMessageId: StateFlow<String> = _editingMessageId.asStateFlow()
    val selectedMedia = media.selected
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()
    val locationShareState: StateFlow<LocationShareState> = _locationShareState.asStateFlow()

    // Saving starts once the stored draft was read, so an unread draft is never overwritten.
    private var draftRead = false
    private var parked: ParkedDraft? = null

    // Saves run one after the other in the application scope, so leaving the chat does not cut the last one off.
    private val saves = Channel<ConversationDraft>(Channel.UNLIMITED)

    /**
     * Opens the conversation's draft, adds what another app shared to this chat, and keeps it saved.
     * [onMissingAttachments] hears of draft attachments left out, [onSharedItemsSkipped] of shared items that did not fit.
     */
    @OptIn(FlowPreview::class)
    internal fun bind(
        conversationId: String,
        scope: CoroutineScope,
        onMissingAttachments: (Int) -> Unit,
        onSharedItemsSkipped: (Int) -> Unit
    ) {
        this.conversationId = conversationId
        applicationScope.launch {
            for (draft in saves) saveDraft(draft).onFailure { logger.error(it) { "Could not save the draft" } }
        }
        scope.launch {
            val stored = getDraft(conversationId).getOrElse { failure ->
                logger.error(failure) { "Could not open the draft" }
                return@launch
            }
            if (stored != null) restore(stored, onMissingAttachments)
            draftRead = true
            // A share picked for this chat may still be copying; the composer is usable meanwhile.
            launch { takePendingShare(conversationId)?.let { shared -> addShared(shared, onSharedItemsSkipped) } }
            combine(_messageText, _replyToMessageId, _editingMessageId, media.selected) { _, _, _, _ -> currentDraft() }
                .drop(1)
                .debounce(SAVE_DELAY_MILLISECONDS.milliseconds)
                .collect(::persist)
        }
    }

    fun setSending(sending: Boolean) {
        _isSending.value = sending
    }

    val draft = combine(_messageText, _replyToMessageId, _editingMessageId) { text, reply, edit ->
        ComposerDraft(text, reply.takeIf(String::isNotBlank), edit.takeIf(String::isNotBlank))
    }
    val runtime =
        combine(selectedMedia, _isSending, _locationShareState) { selected, sending, location ->
            ComposerRuntime(selected, sending, location)
        }

    fun textChanged(text: String) {
        _messageText.value = text
    }

    fun reply(messageId: String) {
        _editingMessageId.value = ""
        _replyToMessageId.value = messageId
    }

    fun clearReply() {
        _replyToMessageId.value = ""
    }

    /** The draft is saved and set aside, then the composer holds the message's text. */
    fun edit(messageId: String, text: String) {
        if (_editingMessageId.value.isBlank()) {
            saveNow()
            parked = ParkedDraft(_messageText.value, _replyToMessageId.value, media.releaseSelection())
        }
        _replyToMessageId.value = ""
        _editingMessageId.value = messageId
        _messageText.value = text
    }

    /** Editing ended, saved or cancelled: the parked draft comes back. */
    fun finishEdit() {
        val draft = parked
        parked = null
        _editingMessageId.value = ""
        _messageText.value = draft?.text.orEmpty()
        _replyToMessageId.value = draft?.replyToMessageId.orEmpty()
        media.restore(draft?.media.orEmpty())
    }

    /**
     * Empties the composer as soon as a message is sent and drops the draft at once (it must not come back after a
     * crash); the media files are returned, to be deleted once sending is over.
     */
    fun takeForSending(): List<MediaSelectionUi> {
        _messageText.value = ""
        _replyToMessageId.value = ""
        _editingMessageId.value = ""
        parked = null
        val sent = media.releaseSelection()
        saveNow()
        return sent
    }

    /** Saves the draft right away: the app goes to the background or a message is edited. */
    fun saveNow() {
        if (draftRead) persist(currentDraft())
    }

    /** The chat is closed: the draft is saved a last time. */
    fun leave() {
        saveNow()
        saves.close()
    }

    fun transitionLocation(event: LocationShareEvent) {
        _locationShareState.value =
            LocationShareStateMachine.transition(locationShareState.value, event)
    }

    /** Prepare parts synchronously; the caller sends via existing group/direct message use cases. */
    fun prepareParts(): Result<List<MessagePart>> = safeCall(logFailure = false) {
        val text = messageText.value.trim()
        val selected = selectedMedia.value
        if (text.isEmpty() && selected.isEmpty()) return@safeCall emptyList()
        buildList {
            if (text.isNotEmpty()) {
                add(
                    Text(
                        id = IdGenerator.generate(prefix = "text"),
                        text = text
                    )
                )
            }
            addAll(selected.map { it.toMessagePart() })
        }
    }

    // A draft is restored only into an untouched composer.
    private fun restore(stored: RestoredConversationDraft, onMissingAttachments: (Int) -> Unit) {
        val untouched =
            _messageText.value.isEmpty() && _replyToMessageId.value.isEmpty() &&
                _editingMessageId.value.isEmpty() && media.selected.value.isEmpty()
        if (!untouched) return
        _messageText.value = stored.draft.text
        _replyToMessageId.value = stored.draft.replyToMessageId.orEmpty()
        media.restore(stored.draft.media.map { it.toUi() })
        if (stored.missingAttachmentCount > 0) onMissingAttachments(stored.missingAttachmentCount)
    }

    // Shared content goes after what the composer already holds, within the attachment limits.
    private fun addShared(shared: SharedContent, onSkipped: (Int) -> Unit) {
        if (shared.text.isNotEmpty()) {
            val current = _messageText.value.trimEnd()
            _messageText.value = if (current.isEmpty()) shared.text else "$current\n${shared.text}"
        }
        val kept = media.selected.value.toMutableList()
        val dropped = mutableListOf<MediaSelectionUi>()
        for (item in shared.media.map { it.toUi() }) {
            val fits =
                kept.size < MessageAttachmentPolicy.MAX_ATTACHMENTS_PER_MESSAGE &&
                    kept.sumOf(MediaSelectionUi::byteSize) + item.byteSize <= MessageAttachmentPolicy.MAX_TOTAL_ATTACHMENT_BYTES
            if (fits) kept += item else dropped += item
        }
        media.restore(kept)
        media.deleteLocalCopies(dropped)
        persist(currentDraft())
        val skipped = shared.skippedCount + dropped.size
        if (skipped > 0) onSkipped(skipped)
    }

    // While editing, the parked draft is what is kept.
    private fun currentDraft(): ConversationDraft {
        val draft = parked
        return if (_editingMessageId.value.isNotBlank() && draft != null) {
            ConversationDraft(
                conversationId = conversationId,
                text = draft.text,
                replyToMessageId = draft.replyToMessageId.takeIf(String::isNotBlank),
                media = draft.media.map { it.toDomain() }
            )
        } else {
            ConversationDraft(
                conversationId = conversationId,
                text = _messageText.value,
                replyToMessageId = _replyToMessageId.value.takeIf(String::isNotBlank),
                media = media.selected.value.map { it.toDomain() }
            )
        }
    }

    private fun persist(draft: ConversationDraft) {
        saves.trySend(draft)
    }

    private data class ParkedDraft(
        val text: String,
        val replyToMessageId: String,
        val media: List<MediaSelectionUi>
    )

    private companion object {
        const val SAVE_DELAY_MILLISECONDS = 1_000L
    }
}

data class ComposerDraft(
    val text: String,
    val replyToMessageId: String?,
    val editingMessageId: String?
)

data class ComposerRuntime(
    val media: List<MediaSelectionUi>,
    val isSending: Boolean,
    val locationShareState: LocationShareState
)
