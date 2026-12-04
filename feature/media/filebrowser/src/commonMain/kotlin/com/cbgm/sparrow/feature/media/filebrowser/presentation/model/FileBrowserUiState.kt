package com.cbgm.sparrow.feature.media.filebrowser.presentation.model

data class FileBrowserUiState(
    val currentDirectoryName: String = "Files",
    val breadcrumbs: List<FilePickerBreadcrumbUi> = emptyList(),
    val entries: List<FileBrowserEntryUi> = emptyList(),
    val searchQuery: String = "",
    val sortMode: FilePickerSortModeUi = FilePickerSortModeUi.NAME,
    val sortAscending: Boolean = true,
    val selectedReferences: Set<String> = emptySet(),
    val selectedCount: Int = 0,
    val selectionCapacity: Int = 0,
    val requiresFileAccess: Boolean = false,
    val isLoading: Boolean = true,
    val isConfirming: Boolean = false,
    val errorMessage: String? = null
) {
    val canConfirm: Boolean
        get() = selectedCount > 0 && !isLoading && !isConfirming
}

data class FilePickerBreadcrumbUi(
    val reference: String,
    val displayName: String
)

data class FileBrowserEntryUi(
    val reference: String,
    val displayName: String,
    val kind: FileBrowserEntryKindUi,
    val sizeText: String?,
    val typeText: String?,
    val isBlocked: Boolean
) {
    val isDirectory: Boolean
        get() = kind == FileBrowserEntryKindUi.DIRECTORY
}

enum class FileBrowserEntryKindUi {
    DIRECTORY,
    IMAGE,
    VIDEO,
    AUDIO,
    PDF,
    TEXT,
    ARCHIVE,
    OTHER
}

enum class FilePickerSortModeUi {
    NAME,
    SIZE,
    TYPE
}
