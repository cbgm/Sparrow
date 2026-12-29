package com.cbgm.sparrow.feature.polls.presentation.create

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessageAttachmentPolicy
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.navigation.requireRouteArgument
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.core.util.time.formatMessageTimestamp
import com.cbgm.sparrow.feature.media.domain.model.VisualMediaSelection
import com.cbgm.sparrow.feature.media.domain.usecase.DeleteMediaSelectionFilesUseCase
import com.cbgm.sparrow.feature.media.presentation.mapper.toDomain
import com.cbgm.sparrow.feature.media.presentation.mapper.toUi
import com.cbgm.sparrow.feature.media.presentation.model.MediaSelectionResultUi
import com.cbgm.sparrow.feature.media.presentation.model.MediaSourceUi
import com.cbgm.sparrow.feature.media.presentation.model.MediaTypeUi
import com.cbgm.sparrow.feature.media.presentation.model.VisualMediaSelectionUi
import com.cbgm.sparrow.feature.media.presentation.model.localFilePaths
import com.cbgm.sparrow.feature.polls.domain.model.PollConstants.MAX_DESCRIPTION_LENGTH
import com.cbgm.sparrow.feature.polls.domain.model.PollConstants.MAX_EXPIRY_MINUTES
import com.cbgm.sparrow.feature.polls.domain.model.PollConstants.MAX_MEDIA_ITEMS
import com.cbgm.sparrow.feature.polls.domain.model.PollConstants.MAX_OPTIONS
import com.cbgm.sparrow.feature.polls.domain.model.PollConstants.MAX_QUESTION_LENGTH
import com.cbgm.sparrow.feature.polls.domain.model.PollConstants.MIN_OPTIONS
import com.cbgm.sparrow.feature.polls.domain.model.PollDraft
import com.cbgm.sparrow.feature.polls.domain.model.RestoredPollDraft
import com.cbgm.sparrow.feature.polls.domain.usecase.DeletePollDraftUseCase
import com.cbgm.sparrow.feature.polls.domain.usecase.FinishPollUseCase
import com.cbgm.sparrow.feature.polls.domain.usecase.GetPollDraftUseCase
import com.cbgm.sparrow.feature.polls.domain.usecase.SavePollDraftUseCase
import com.cbgm.sparrow.feature.polls.presentation.create.mapper.toPoll
import com.cbgm.sparrow.feature.polls.presentation.create.model.CreatePollUiEvent
import com.cbgm.sparrow.feature.polls.presentation.create.model.CreatePollUiState
import com.cbgm.sparrow.feature.polls.presentation.create.model.PollOptionEditorUi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * Creates a poll for one group. What is entered is kept as the group's poll draft: saved about a second after the last
 * change and at once when the screen or the app is left, and opened again with the screen.
 */
@OptIn(FlowPreview::class)
class CreatePollViewModel(
    savedStateHandle: SavedStateHandle,
    private val deleteMediaSelectionFiles: DeleteMediaSelectionFilesUseCase,
    private val finishPoll: FinishPollUseCase,
    private val getDraft: GetPollDraftUseCase,
    private val saveDraft: SavePollDraftUseCase,
    private val deleteDraft: DeletePollDraftUseCase,
    private val applicationScope: ApplicationCoroutineScope
) : BaseViewModel() {
    private val groupId = savedStateHandle.requireRouteArgument<String>(AppRoute.CreatePoll::groupId.name)
    private val pollId = IdGenerator.generate("poll")
    private val logger = SparrowLog.withTag("CreatePollViewModel")
    private val _uiState = MutableStateFlow(initialState())
    val uiState: StateFlow<CreatePollUiState> = _uiState.asStateFlow()

    // Saving starts once the stored draft was read and stops once the poll was sent or the draft discarded.
    private var draftRead = false
    private var draftEnded = false

    // Draft writes run one after the other in the application scope, so leaving the screen does not cut one off.
    private val draftWrites = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    init {
        applicationScope.launch { for (write in draftWrites) write() }
        viewModelScope.launch {
            val stored = getDraft(groupId).getOrElse { failure ->
                logger.error(failure) { "Could not open the poll draft" }
                return@launch
            }
            if (stored != null) restore(stored)
            draftRead = true
            _uiState.map { it.toDraft() }
                .distinctUntilChanged()
                .drop(1)
                .debounce(SAVE_DELAY_MILLISECONDS.milliseconds)
                .collect(::persist)
        }
    }

    fun onUiEvent(event: CreatePollUiEvent) {
        if (_uiState.value.isSending) return
        when (event) {
            CreatePollUiEvent.BackClicked -> onBackClicked()
            CreatePollUiEvent.CreateClicked -> createPoll()
            CreatePollUiEvent.DiscardClicked -> _uiState.update { it.copy(isDiscardConfirmationVisible = true) }
            CreatePollUiEvent.DiscardConfirmed -> discardDraft()
            CreatePollUiEvent.DiscardDismissed -> _uiState.update { it.copy(isDiscardConfirmationVisible = false) }
            is CreatePollUiEvent.QuestionChanged -> updateQuestion(event.value)
            is CreatePollUiEvent.DescriptionChanged -> updateDescription(event.value)
            is CreatePollUiEvent.OptionChanged -> updateOption(event.id, event.value)
            is CreatePollUiEvent.RemoveOptionClicked -> removeOption(event.id)
            is CreatePollUiEvent.MediaSelectionChanged -> updateMedia(event.result)
            is CreatePollUiEvent.RemoveMediaClicked -> removeMedia(event.id)
            is CreatePollUiEvent.ExpiryEnabledChanged -> updateExpiryEnabled(event.enabled)
            is CreatePollUiEvent.ExpiryMinutesChanged -> updateExpiryMinutes(event.value)
            is CreatePollUiEvent.MultipleSelectionChanged -> updateMultipleSelection(event.enabled)
            is CreatePollUiEvent.VoteChangeChanged -> updateVoteChange(event.enabled)
            is CreatePollUiEvent.AnonymousChanged -> updateAnonymous(event.enabled)
        }
    }

    // The draft stays, with its pictures.
    private fun onBackClicked() {
        saveDraftNow()
        navigator.popBackStack()
    }

    private fun discardDraft() {
        val media = _uiState.value.media
        draftEnded = true
        _uiState.update { it.copy(media = emptyList(), isDiscardConfirmationVisible = false).validated() }
        draftWrites.trySend {
            deleteDraft(groupId).onFailure { logger.error(it) { "Could not discard the poll draft" } }
        }
        deletePendingSelections(media)
        navigator.popBackStack()
    }

    /** The app goes to the background: the draft is saved at once, the process may end. */
    fun saveDraftNow() {
        if (draftRead && !draftEnded) persist(_uiState.value.toDraft())
    }

    private fun persist(draft: PollDraft) {
        if (draftEnded) return
        draftWrites.trySend {
            saveDraft(draft).onFailure { logger.error(it) { "Could not save the poll draft" } }
        }
    }

    // A draft is restored only into an untouched form.
    private fun restore(stored: RestoredPollDraft) {
        if (!_uiState.value.toDraft().isEmpty) return
        val draft = stored.draft
        _uiState.update { state ->
            state.copy(
                question = draft.question,
                description = draft.description,
                options =
                    draft.options.map { PollOptionEditorUi(id = IdGenerator.generate("poll-option"), text = it) }
                        .let { options ->
                            options + List((MIN_OPTIONS - options.size).coerceAtLeast(0)) {
                                PollOptionEditorUi(id = IdGenerator.generate("poll-option"))
                            }
                        }.withEmptyLastOption(),
                media = draft.media.map { it.toUi() as VisualMediaSelectionUi },
                expiryEnabled = draft.expiryEnabled,
                expiryMinutes = draft.expiryMinutes,
                allowMultipleSelection = draft.allowMultipleSelection,
                allowVoteChange = draft.allowVoteChange,
                isAnonymous = draft.isAnonymous,
                draftSavedAt = formatMessageTimestamp(draft.updatedAtEpochMilliseconds),
                missingPictureCount = stored.missingPictureCount
            ).validated()
        }
    }

    private fun CreatePollUiState.toDraft(): PollDraft =
        PollDraft(
            groupId = groupId,
            question = question,
            description = description,
            options = options.map(PollOptionEditorUi::text).dropLastWhile(String::isEmpty),
            media = media.map { it.toDomain() as VisualMediaSelection },
            expiryEnabled = expiryEnabled,
            expiryMinutes = expiryMinutes,
            allowMultipleSelection = allowMultipleSelection,
            allowVoteChange = allowVoteChange,
            isAnonymous = isAnonymous
        )

    private fun updateQuestion(value: String) {
        _uiState.update { it.copy(question = value.take(MAX_QUESTION_LENGTH)).validated() }
    }

    private fun updateDescription(value: String) {
        _uiState.update { it.copy(description = value.take(MAX_DESCRIPTION_LENGTH)).validated() }
    }

    private fun updateOption(id: String, value: String) {
        _uiState.update { state ->
            state.copy(
                options = state.options.map { option ->
                    if (option.id == id) option.copy(text = value) else option
                }.withEmptyLastOption()
            ).validated()
        }
    }

    private fun removeOption(id: String) {
        _uiState.update { state ->
            if (state.options.size <= MIN_OPTIONS) {
                state
            } else {
                state.copy(options = state.options.filterNot { it.id == id }.withEmptyLastOption()).validated()
            }
        }
    }

    private fun updateMedia(result: MediaSelectionResultUi) {
        when (result) {
            MediaSelectionResultUi.Dismissed -> Unit
            is MediaSelectionResultUi.Error -> Unit
            is MediaSelectionResultUi.Selected -> applySelectedMedia(result.media.mapNotNull { it as? VisualMediaSelectionUi })
        }
    }

    private fun applySelectedMedia(candidate: List<VisualMediaSelectionUi>) {
        val previous = _uiState.value.media
        val limited = candidate.take(MAX_MEDIA_ITEMS)
        val newItems = limited.filterNot { item -> previous.any { it.id == item.id } }

        if (!isValidPollMedia(limited)) {
            deletePendingSelections(newItems)
            return
        }

        val removed = previous.filterNot { current -> limited.any { it.id == current.id } }
        _uiState.update { it.copy(media = limited).validated() }
        deletePendingSelections(removed)
    }

    private fun removeMedia(id: String) {
        val removed = _uiState.value.media.firstOrNull { it.id == id } ?: return
        _uiState.update { state -> state.copy(media = state.media.filterNot { it.id == id }).validated() }
        deletePendingSelections(listOf(removed))
    }

    private fun isValidPollMedia(media: List<VisualMediaSelectionUi>): Boolean {
        if (media.size > MAX_MEDIA_ITEMS) return false
        if (media.any { it.source != MediaSourceUi.GALLERY }) return false
        if (media.map(VisualMediaSelectionUi::id).distinct().size != media.size) return false
        if (media.sumOf(VisualMediaSelectionUi::byteSize) > MessageAttachmentPolicy.MAX_TOTAL_ATTACHMENT_BYTES) return false

        return media.all { item ->
            item.type == MediaTypeUi.IMAGE &&
                item.byteSize in 1..MessageAttachmentPolicy.MAX_IMAGE_BYTES.toLong() &&
                item.mimeType.startsWith("image/") &&
                item.width != null && item.height != null
        }
    }

    private fun deletePendingSelections(media: List<VisualMediaSelectionUi>) {
        if (media.isEmpty()) return
        applicationScope.launch {
            deleteMediaSelectionFiles(media.flatMap { it.localFilePaths })
        }
    }

    private fun updateExpiryEnabled(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                expiryEnabled = enabled,
                expiryMinutes = if (enabled) state.expiryMinutes else "",
                expiryInvalid = false
            ).validated()
        }
    }

    private fun updateExpiryMinutes(value: String) {
        val minutes = value.filter(Char::isDigit)
        _uiState.update { it.copy(expiryMinutes = minutes).validated() }
    }

    private fun updateMultipleSelection(enabled: Boolean) {
        _uiState.update { it.copy(allowMultipleSelection = enabled).validated() }
    }

    private fun updateVoteChange(enabled: Boolean) {
        _uiState.update { it.copy(allowVoteChange = enabled).validated() }
    }

    private fun updateAnonymous(enabled: Boolean) {
        _uiState.update { it.copy(isAnonymous = enabled).validated() }
    }

    private fun createPoll() {
        val state = _uiState.value.validated()
        _uiState.value = state
        if (!state.canCreate) return
        _uiState.value = state.copy(isSending = true, canCreate = false)
        viewModelScope.launch {
            try {
                finishPoll(
                    state.toPoll(
                        id = pollId,
                        nowEpochMilliseconds = SystemClock.nowEpochMilliseconds()
                    )
                )
                    .onSuccess {
                        // The pictures now belong to the poll being sent; the draft ends without them.
                        draftEnded = true
                        val emptied = _uiState.value.toDraft().copy(question = "", description = "", options = emptyList(), media = emptyList())
                        draftWrites.trySend {
                            saveDraft(emptied).onFailure { logger.error(it) { "Could not remove the draft of a sent poll" } }
                        }
                        navigator.popBackStack()
                    }
                    .onFailure { error ->
                        logger.warn(error) { "Poll could not be finished" }
                    }
            } finally {
                _uiState.update { it.copy(isSending = false).validated() }
            }
        }
    }

    private fun CreatePollUiState.validated(): CreatePollUiState {
        val validOptions = options.count { it.text.isNotBlank() } in MIN_OPTIONS..MAX_OPTIONS
        val parsedExpiryMinutes = expiryMinutes.toLongOrNull()
        val validExpiry =
            !expiryEnabled ||
                parsedExpiryMinutes != null && parsedExpiryMinutes in 1L..MAX_EXPIRY_MINUTES

        return copy(
            expiryInvalid = expiryEnabled && expiryMinutes.isNotBlank() && !validExpiry,
            canCreate = !isSending && question.isNotBlank() && validOptions && validExpiry && isValidPollMedia(media),
            canDiscard = !toDraft().isEmpty || draftSavedAt != null
        )
    }

    private fun List<PollOptionEditorUi>.withEmptyLastOption(): List<PollOptionEditorUi> =
        if (size < MAX_OPTIONS && last().text.isNotBlank()) {
            this + PollOptionEditorUi(id = IdGenerator.generate("poll-option"))
        } else {
            this
        }

    override fun onCleared() {
        saveDraftNow()
        draftWrites.close()
    }

    private companion object {
        const val SAVE_DELAY_MILLISECONDS = 1_000L
    }

    private fun initialState(): CreatePollUiState =
        CreatePollUiState(
            options = List(MIN_OPTIONS) { PollOptionEditorUi(id = IdGenerator.generate("poll-option")) }
        ).validated()
}
