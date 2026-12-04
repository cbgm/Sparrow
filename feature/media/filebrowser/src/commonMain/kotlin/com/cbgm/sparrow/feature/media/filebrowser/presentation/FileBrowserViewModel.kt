package com.cbgm.sparrow.feature.media.filebrowser.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.error.userFacingError
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.navigation.requireRouteArgument
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.media.domain.repository.MediaSelectionFileRepository
import com.cbgm.sparrow.feature.media.domain.usecase.PrepareMediaSelectionUseCase
import com.cbgm.sparrow.feature.media.filebrowser.domain.model.FileBrowserDirectory
import com.cbgm.sparrow.feature.media.filebrowser.domain.model.FileBrowserEntry
import com.cbgm.sparrow.feature.media.filebrowser.domain.usecase.BrowseFileDirectoryUseCase
import com.cbgm.sparrow.feature.media.filebrowser.domain.usecase.CheckFileBrowserAccessUseCase
import com.cbgm.sparrow.feature.media.filebrowser.domain.usecase.GetFileBrowserRootUseCase
import com.cbgm.sparrow.feature.media.filebrowser.domain.usecase.ReadFileBrowserEntryUseCase
import com.cbgm.sparrow.feature.media.filebrowser.domain.usecase.SetFileBrowserRootUseCase
import com.cbgm.sparrow.feature.media.filebrowser.presentation.mapper.toFilePickerEntriesUi
import com.cbgm.sparrow.feature.media.filebrowser.presentation.model.FileBrowserUiEvent
import com.cbgm.sparrow.feature.media.filebrowser.presentation.model.FileBrowserUiState
import com.cbgm.sparrow.feature.media.filebrowser.presentation.model.FilePickerBreadcrumbUi
import com.cbgm.sparrow.feature.media.filebrowser.presentation.model.FilePickerSortModeUi
import com.cbgm.sparrow.feature.media.presentation.filepicker.FilePickerSessionController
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

class FileBrowserViewModel(
    savedStateHandle: SavedStateHandle,
    private val sessions: FilePickerSessionController,
    private val checkAccess: CheckFileBrowserAccessUseCase,
    private val setRoot: SetFileBrowserRootUseCase,
    private val getRoot: GetFileBrowserRootUseCase,
    private val browseDirectory: BrowseFileDirectoryUseCase,
    private val readFile: ReadFileBrowserEntryUseCase,
    private val mediaFiles: MediaSelectionFileRepository,
    private val prepareMediaSelection: PrepareMediaSelectionUseCase
) : BaseViewModel() {
    private val sessionId = savedStateHandle.requireRouteArgument<String>(AppRoute.FilePicker::sessionId.name)
    private val session = sessions.snapshot(sessionId)
    private val blockedSourceReferences = session?.blockedSourceReferences.orEmpty()
    private val directoryStack = mutableListOf<DirectoryState>()
    private var rawEntries: List<FileBrowserEntry> = emptyList()
    private var entriesByReference: Map<String, FileBrowserEntry> = emptyMap()

    private val _uiState =
        MutableStateFlow(
            FileBrowserUiState(
                selectionCapacity = session?.maxItems ?: 0,
                errorMessage = if (session == null) "File picker session is no longer available" else null
            )
        )
    val uiState: StateFlow<FileBrowserUiState> = _uiState.asStateFlow()

    init {
        if (session != null) refreshAccessAndOpenRoot()
    }

    fun dismissSessionIfActive() {
        if (sessions.isActive(sessionId)) sessions.dismiss(sessionId)
    }

    fun onUiEvent(event: FileBrowserUiEvent) {
        when (event) {
            FileBrowserUiEvent.BackClicked -> handleBack()
            FileBrowserUiEvent.CloseClicked -> closePicker()
            FileBrowserUiEvent.GrantFileAccessClicked -> Unit
            is FileBrowserUiEvent.FileAccessReturned -> handleFileAccessReturned(event.rootReference)
            is FileBrowserUiEvent.FileAccessError -> handleFileAccessError(event.message)
            is FileBrowserUiEvent.EntryClicked -> handleEntryClick(event.reference)
            is FileBrowserUiEvent.BreadcrumbClicked -> navigateToBreadcrumb(event.reference)
            is FileBrowserUiEvent.SearchChanged -> updateSearch(event.query)
            FileBrowserUiEvent.SearchCleared -> updateSearch("")
            is FileBrowserUiEvent.SortSelected -> updateSort(event.mode)
            FileBrowserUiEvent.SortDirectionToggled -> toggleSortDirection()
            FileBrowserUiEvent.ConfirmClicked -> confirmSelection()
        }
    }

    private fun handleFileAccessError(message: String) {
        SparrowLog.error("FileBrowserViewModel", message)
        sessions.reportError(sessionId, message)
        viewModelScope.launch {
            val text = getString(Res.string.feature_media_open_failed)
            _uiState.update { state -> state.copy(errorMessage = text, isLoading = false) }
        }
    }

    private fun handleFileAccessReturned(rootReference: String?) {
        if (rootReference == null) {
            refreshAccessAndOpenRoot()
            return
        }

        viewModelScope.launch {
            _uiState.update { state -> state.copy(isLoading = true, errorMessage = null) }
            setRoot(rootReference)
                .onSuccess { refreshAccessAndOpenRoot() }
                .onFailure { showError(it) }
        }
    }

    private fun refreshAccessAndOpenRoot() {
        if (!checkAccess().getOrDefault(false)) {
            _uiState.update { state ->
                state.copy(
                    requiresFileAccess = true,
                    isLoading = false,
                    errorMessage = null
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { state -> state.copy(requiresFileAccess = false, isLoading = true, errorMessage = null) }
            getRoot()
                .onSuccess(::openRoot)
                .onFailure { showError(it) }
        }
    }

    private fun openRoot(root: FileBrowserDirectory) {
        directoryStack.clear()
        directoryStack += DirectoryState(root.reference, root.displayName)
        loadDirectory(root.reference)
    }

    private fun handleBack() {
        if (directoryStack.size <= 1) {
            sessions.dismiss(sessionId)
            navigator.popBackStack()
            return
        }

        directoryStack.removeAt(directoryStack.lastIndex)
        loadDirectory(directoryStack.last().reference)
    }

    private fun closePicker() {
        sessions.dismiss(sessionId)
        navigator.popBackStack()
    }

    private fun navigateToBreadcrumb(reference: String) {
        val targetIndex = directoryStack.indexOfFirst { it.reference == reference }
        if (targetIndex < 0 || targetIndex == directoryStack.lastIndex) return
        while (directoryStack.lastIndex > targetIndex) directoryStack.removeAt(directoryStack.lastIndex)
        loadDirectory(reference)
    }

    private fun handleEntryClick(reference: String) {
        val entry = entriesByReference[reference] ?: return
        if (entry.isDirectory) {
            directoryStack += DirectoryState(entry.reference, entry.displayName)
            loadDirectory(entry.reference)
        } else {
            toggleFile(entry)
        }
    }

    private fun loadDirectory(reference: String) {
        viewModelScope.launch {
            setLoading()
            browseDirectory(reference)
                .onSuccess { entries ->
                    rawEntries = entries
                    entriesByReference = entries.associateBy(FileBrowserEntry::reference)
                    _uiState.update { state ->
                        state.copy(
                            currentDirectoryName = directoryStack.lastOrNull()?.displayName ?: "Files",
                            breadcrumbs =
                                directoryStack.map { directory ->
                                    FilePickerBreadcrumbUi(
                                        reference = directory.reference,
                                        displayName = directory.displayName
                                    )
                                },
                            searchQuery = "",
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                    publishEntries()
                }
                .onFailure { showError(it) }
        }
    }

    private fun toggleFile(entry: FileBrowserEntry) {
        if (entry.sourceReference != null && entry.sourceReference in blockedSourceReferences) return

        _uiState.update { state ->
            val selected = state.selectedReferences.toMutableSet()
            if (!selected.add(entry.reference)) {
                selected.remove(entry.reference)
            } else if (selected.size > state.selectionCapacity) {
                return@update state.copy(errorMessage = "You can select at most ${state.selectionCapacity} file(s)")
            }
            state.copy(
                selectedReferences = selected,
                selectedCount = selected.size,
                errorMessage = null
            )
        }
        publishEntries()
    }

    private fun updateSearch(query: String) {
        _uiState.update { state -> state.copy(searchQuery = query, errorMessage = null) }
        publishEntries()
    }

    private fun updateSort(mode: FilePickerSortModeUi) {
        _uiState.update { state -> state.copy(sortMode = mode) }
        publishEntries()
    }

    private fun toggleSortDirection() {
        _uiState.update { state -> state.copy(sortAscending = !state.sortAscending) }
        publishEntries()
    }

    private fun publishEntries() {
        _uiState.update { state ->
            state.copy(
                entries =
                    rawEntries.toFilePickerEntriesUi(
                        searchQuery = state.searchQuery,
                        sortMode = state.sortMode,
                        sortAscending = state.sortAscending,
                        blockedSourceReferences = blockedSourceReferences
                    )
            )
        }
    }

    private fun confirmSelection() {
        val currentSession = session ?: return
        val selectedReferences = _uiState.value.selectedReferences.toList()
        if (selectedReferences.isEmpty() || _uiState.value.isConfirming) return

        _uiState.update { state -> state.copy(isConfirming = true, errorMessage = null) }
        viewModelScope.launch {
            runCatching {
                val prepared = mutableListOf<MediaSelectionUi>()
                try {
                    selectedReferences.forEach { reference ->
                        prepared += prepareMediaSelection
                            .fromPickedFile(readFile(reference, currentSession.maxFileBytes).getOrThrow())
                            .getOrThrow()
                            .toUi()
                    }
                } catch (error: Exception) {
                    prepared.forEach { selection ->
                        selection.localFilePaths.forEach { path ->
                            mediaFiles.delete(path)
                        }
                    }
                    throw error
                }
                prepared
            }.onSuccess { files ->
                sessions.complete(sessionId, files)
                navigator.popBackStack()
            }.onFailure { error ->
                _uiState.update { state -> state.copy(isConfirming = false) }
                showError(error)
            }
        }
    }

    private fun setLoading() {
        _uiState.update { state -> state.copy(isLoading = true, errorMessage = null) }
    }

    private suspend fun showError(error: Throwable) {
        val message = userFacingError("FileBrowserViewModel", error, Res.string.feature_media_error_files_load_failed)
        sessions.reportError(sessionId, message)
        _uiState.update { state -> state.copy(isLoading = false, isConfirming = false, errorMessage = message) }
    }
}

private data class DirectoryState(
    val reference: String,
    val displayName: String
)
