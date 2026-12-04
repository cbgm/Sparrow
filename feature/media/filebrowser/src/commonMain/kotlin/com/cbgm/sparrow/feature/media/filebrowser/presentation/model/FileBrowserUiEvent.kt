package com.cbgm.sparrow.feature.media.filebrowser.presentation.model

sealed interface FileBrowserUiEvent {
    data object BackClicked : FileBrowserUiEvent

    data object CloseClicked : FileBrowserUiEvent

    data object GrantFileAccessClicked : FileBrowserUiEvent

    data class FileAccessReturned(
        val rootReference: String?
    ) : FileBrowserUiEvent

    data class FileAccessError(
        val message: String
    ) : FileBrowserUiEvent

    data class EntryClicked(
        val reference: String
    ) : FileBrowserUiEvent

    data class BreadcrumbClicked(
        val reference: String
    ) : FileBrowserUiEvent

    data class SearchChanged(
        val query: String
    ) : FileBrowserUiEvent

    data object SearchCleared : FileBrowserUiEvent

    data class SortSelected(
        val mode: FilePickerSortModeUi
    ) : FileBrowserUiEvent

    data object SortDirectionToggled : FileBrowserUiEvent

    data object ConfirmClicked : FileBrowserUiEvent
}
