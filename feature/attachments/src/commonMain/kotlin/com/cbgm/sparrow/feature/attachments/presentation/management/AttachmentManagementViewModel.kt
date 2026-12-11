package com.cbgm.sparrow.feature.attachments.presentation.management

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.base.messagepart.ui.mapper.toMessagePartUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.FileUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.ImageUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.MessagePartUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.VideoUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.VoiceUi
import com.cbgm.sparrow.core.ui.error.userFacingError
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.navigation.requireRouteArgument
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.core.util.time.localEpochDay
import com.cbgm.sparrow.feature.attachments.domain.usecase.DeleteLocalAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveLocalAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentDateRange
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentManagementTab
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentManagementUiEvent
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentManagementUiState
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentTimeSpan
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_attachments_error_delete_failed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AttachmentManagementViewModel(
    savedStateHandle: SavedStateHandle,
    observeLocalAttachments: ObserveLocalAttachmentsUseCase,
    private val deleteLocalAttachments: DeleteLocalAttachmentsUseCase
) : BaseViewModel() {
    private val conversationId =
        savedStateHandle.requireRouteArgument<String>(AppRoute.AttachmentManagement::conversationId.name)
    private val localState = MutableStateFlow(AttachmentManagementLocalState())

    // Map attachments and index IDs only when the source emits, not on selection changes.
    // uiState is the only exposed StateFlow; the snapshot is an intermediate Flow value.
    val uiState = combine(
        observeLocalAttachments(conversationId).map { records ->
            val items = records.mapNotNull { record ->
                record.part.toMessagePartUi()
                    .takeIf { part -> part is ImageUi || part is VideoUi || part is FileUi || part is VoiceUi }
                    ?.let { part -> part to record.createdAtEpochMilliseconds }
            }
            AttachmentSnapshot(
                items = items.map { (part, _) -> part },
                createdAtById = items.associate { (part, createdAt) -> part.id to createdAt }
            )
        },
        localState
    ) { snapshot, local ->
        val nowEpochMilliseconds = SystemClock.nowEpochMilliseconds()
        val visible = snapshot.items.filter { part ->
            isInTimeSpan(
                createdAtEpochMilliseconds = snapshot.createdAtById[part.id] ?: 0L,
                timeSpan = local.timeSpan,
                customRange = local.customRange,
                nowEpochMilliseconds = nowEpochMilliseconds,
                localEpochDayOf = ::localEpochDay
            )
        }
        val visibleIds = visible.mapTo(mutableSetOf(), MessagePartUi::id)
        val selectedIds = local.selectedIds.intersect(visibleIds)
        val viewerAttachmentId = local.viewerAttachmentId?.takeIf(visibleIds::contains)

        AttachmentManagementUiState(
            attachments = visible,
            createdAtById = snapshot.createdAtById,
            selectedTab = local.selectedTab,
            timeSpan = local.timeSpan,
            customRange = local.customRange,
            showDateRangePicker = local.showDateRangePicker,
            isSelectionMode = local.isSelectionMode,
            selectedIds = selectedIds,
            viewerAttachmentId = viewerAttachmentId,
            isDeleting = local.isDeleting,
            showDeleteConfirmation = local.showDeleteConfirmation,
            deleteError = local.deleteError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AttachmentManagementUiState()
    )

    fun onUiEvent(event: AttachmentManagementUiEvent) {
        when (event) {
            AttachmentManagementUiEvent.BackClicked -> navigateBack()

            is AttachmentManagementUiEvent.TabSelected ->
                localState.update { state -> state.copy(selectedTab = event.tab) }

            AttachmentManagementUiEvent.SelectionStarted ->
                localState.update { state ->
                    state.copy(
                        isSelectionMode = true,
                        selectedIds = emptySet(),
                        viewerAttachmentId = null
                    )
                }

            AttachmentManagementUiEvent.SelectionCleared -> clearSelection()
            AttachmentManagementUiEvent.SelectAllClicked -> toggleSelectAll()
            is AttachmentManagementUiEvent.TimeSpanSelected -> selectTimeSpan(event.timeSpan)
            is AttachmentManagementUiEvent.CustomRangeSelected -> selectCustomRange(event.range)
            AttachmentManagementUiEvent.CustomRangeDismissed ->
                localState.update { state -> state.copy(showDateRangePicker = false) }
            is AttachmentManagementUiEvent.AttachmentClicked -> handleAttachmentClick(event.attachmentId)
            AttachmentManagementUiEvent.DeleteSelectedClicked ->
                localState.update { state ->
                    state.copy(showDeleteConfirmation = state.selectedIds.isNotEmpty())
                }

            AttachmentManagementUiEvent.DeleteConfirmed -> deleteSelected()
            AttachmentManagementUiEvent.DeleteDismissed ->
                localState.update { state -> state.copy(showDeleteConfirmation = false) }

            AttachmentManagementUiEvent.ViewerDismissed ->
                localState.update { state -> state.copy(viewerAttachmentId = null) }

            is AttachmentManagementUiEvent.ViewerError ->
                localState.update { state -> state.copy(deleteError = event.message) }
        }
    }

    private fun handleAttachmentClick(attachmentId: String) {
        if (uiState.value.isSelectionMode) {
            toggleSelection(attachmentId)
            return
        }

        // Only pictures and videos open the viewer; a voice message plays in its own row.
        if (
            uiState.value.attachments.none { attachment ->
                attachment.id == attachmentId && (attachment is ImageUi || attachment is VideoUi)
            }
        ) {
            return
        }

        localState.update { state -> state.copy(viewerAttachmentId = attachmentId) }
    }

    private fun toggleSelection(attachmentId: String) {
        localState.update { state ->
            val updated = state.selectedIds.toMutableSet()
            if (!updated.add(attachmentId)) updated.remove(attachmentId)
            state.copy(selectedIds = updated)
        }
    }

    private fun toggleSelectAll() {
        val state = uiState.value
        if (!state.isSelectionMode) return

        val tabIds = state.tabAttachments.mapTo(mutableSetOf(), MessagePartUi::id)
        localState.update { local ->
            val selected = local.selectedIds.intersect(state.attachments.mapTo(mutableSetOf(), MessagePartUi::id))
            local.copy(selectedIds = if (state.isAllTabSelected) selected - tabIds else selected + tabIds)
        }
    }

    private fun selectTimeSpan(timeSpan: AttachmentTimeSpan) {
        localState.update { state ->
            if (timeSpan == AttachmentTimeSpan.CUSTOM) {
                state.copy(showDateRangePicker = true)
            } else {
                state.copy(timeSpan = timeSpan, showDateRangePicker = false)
            }
        }
    }

    private fun selectCustomRange(range: AttachmentDateRange) {
        localState.update { state ->
            state.copy(
                timeSpan = AttachmentTimeSpan.CUSTOM,
                customRange = range,
                showDateRangePicker = false
            )
        }
    }

    /** Back leaves the selection first, then the screen. */
    private fun navigateBack() {
        if (uiState.value.isSelectionMode) clearSelection() else navigator.popBackStack()
    }

    private fun clearSelection() {
        localState.update { state ->
            state.copy(
                isSelectionMode = false,
                selectedIds = emptySet(),
                showDeleteConfirmation = false
            )
        }
    }

    private fun deleteSelected() {
        val selected = localState.value.selectedIds
        if (selected.isEmpty() || localState.value.isDeleting) return

        localState.update { state ->
            state.copy(
                isDeleting = true,
                showDeleteConfirmation = false,
                deleteError = null
            )
        }

        viewModelScope.launch {
            deleteLocalAttachments(selected)
                .onSuccess {
                    localState.update { state ->
                        state.copy(
                            isSelectionMode = false,
                            selectedIds = emptySet(),
                            isDeleting = false
                        )
                    }
                }.onFailure { error ->
                    localState.update { state ->
                        state.copy(
                            isDeleting = false,
                            deleteError = userFacingError("AttachmentManagementViewModel", error, Res.string.feature_attachments_error_delete_failed)
                        )
                    }
                }
        }
    }
}

private data class AttachmentManagementLocalState(
    val selectedTab: AttachmentManagementTab = AttachmentManagementTab.MEDIA,
    val timeSpan: AttachmentTimeSpan = AttachmentTimeSpan.ALL,
    val customRange: AttachmentDateRange? = null,
    val showDateRangePicker: Boolean = false,
    val isSelectionMode: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val viewerAttachmentId: String? = null,
    val isDeleting: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val deleteError: String? = null
)

private data class AttachmentSnapshot(
    val items: List<MessagePartUi>,
    val createdAtById: Map<String, Long>
)
