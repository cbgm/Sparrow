package com.cbgm.sparrow.feature.media.presentation.filepicker

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.error.userFacingError
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.navigation.requireRouteArgument
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.media.domain.usecase.DeleteMediaSelectionFilesUseCase
import com.cbgm.sparrow.feature.media.domain.usecase.PrepareMediaSelectionUseCase
import com.cbgm.sparrow.feature.media.domain.usecase.ReadPickedFileUseCase
import com.cbgm.sparrow.feature.media.presentation.filepicker.model.SystemFilePickerUiEvent
import com.cbgm.sparrow.feature.media.presentation.filepicker.model.SystemFilePickerUiState
import com.cbgm.sparrow.feature.media.presentation.mapper.toUi
import com.cbgm.sparrow.feature.media.presentation.model.MediaSelectionUi
import com.cbgm.sparrow.feature.media.presentation.model.localFilePaths
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_media_error_files_load_failed
import com.cbgm.sparrow.resources.feature_media_open_failed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/**
 * One file picker session: the platform's own picker chooses the files (no storage permission needed), then they
 * are read and handed to the session's caller. The session belongs to this ViewModel, not to the screen: when the app
 * lock covers the screen after the picker returned, the files are still read and delivered, and the screen leaves
 * only once it is on top again, so closing it never closes the lock screen.
 */
class SystemFilePickerViewModel(
    savedStateHandle: SavedStateHandle,
    private val sessions: FilePickerSessionController,
    private val readFile: ReadPickedFileUseCase,
    private val deleteMediaSelectionFiles: DeleteMediaSelectionFilesUseCase,
    private val prepareMediaSelection: PrepareMediaSelectionUseCase
) : BaseViewModel() {
    private val sessionId = savedStateHandle.requireRouteArgument<String>(AppRoute.FilePicker::sessionId.name)
    private val session = sessions.snapshot(sessionId)

    private val _uiState = MutableStateFlow(SystemFilePickerUiState(allowsMultiple = (session?.maxItems ?: 1) > 1))
    val uiState: StateFlow<SystemFilePickerUiState> = _uiState.asStateFlow()

    init {
        if (session == null) {
            viewModelScope.launch {
                _uiState.update { state -> state.copy(errorMessage = getString(Res.string.feature_media_error_files_load_failed)) }
            }
        }
    }

    fun onUiEvent(event: SystemFilePickerUiEvent) {
        when (event) {
            is SystemFilePickerUiEvent.FilesPicked -> readPicked(event.references)
            is SystemFilePickerUiEvent.PickerFailed -> showPickerFailure(event.message)
            SystemFilePickerUiEvent.CloseClicked -> close()
            SystemFilePickerUiEvent.Finished -> navigator.popBackStack()
            SystemFilePickerUiEvent.ChooseClicked -> _uiState.update { state -> state.copy(errorMessage = null) }
        }
    }

    private fun readPicked(references: List<String>) {
        val currentSession = session ?: return
        val chosen =
            references
                .distinct()
                .filterNot { reference -> reference in currentSession.blockedSourceReferences }
                .take(currentSession.maxItems)
        if (chosen.isEmpty()) {
            sessions.dismiss(sessionId)
            _uiState.update { state -> state.copy(isFinished = true) }
            return
        }

        _uiState.update { state -> state.copy(isReading = true, errorMessage = null) }
        viewModelScope.launch {
            val prepared = mutableListOf<MediaSelectionUi>()
            safeCall(logFailure = false) {
                chosen.forEach { reference ->
                    prepared +=
                        prepareMediaSelection
                            .fromPickedFile(readFile(reference, currentSession.maxFileBytes).getOrThrow())
                            .getOrThrow()
                            .toUi()
                }
            }.onSuccess {
                sessions.complete(sessionId, prepared)
                _uiState.update { state -> state.copy(isReading = false, isFinished = true) }
            }.onFailure { error ->
                deleteMediaSelectionFiles(prepared.flatMap { selection -> selection.localFilePaths })
                val message = userFacingError("SystemFilePickerViewModel", error, Res.string.feature_media_error_files_load_failed)
                sessions.reportError(sessionId, message)
                _uiState.update { state -> state.copy(isReading = false, errorMessage = message) }
            }
        }
    }

    private fun showPickerFailure(message: String) {
        SparrowLog.error("SystemFilePickerViewModel", message)
        sessions.reportError(sessionId, message)
        viewModelScope.launch {
            _uiState.update { state -> state.copy(errorMessage = getString(Res.string.feature_media_open_failed)) }
        }
    }

    private fun close() {
        sessions.dismiss(sessionId)
        navigator.popBackStack()
    }

    // Left with system back, or the app's navigation dropped the screen: the caller gets "dismissed".
    override fun onCleared() {
        if (sessions.isActive(sessionId)) sessions.dismiss(sessionId)
    }
}
