package com.cbgm.sparrow.feature.media.filebrowser.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cbgm.sparrow.core.ui.component.SparrowApprovalButton
import com.cbgm.sparrow.core.ui.component.SparrowLazyScaffold
import com.cbgm.sparrow.core.ui.component.SparrowSearchField
import com.cbgm.sparrow.core.ui.component.SparrowTopBar
import com.cbgm.sparrow.core.ui.component.screenListPadding
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.media.filebrowser.presentation.model.FileBrowserEntryKindUi
import com.cbgm.sparrow.feature.media.filebrowser.presentation.model.FileBrowserEntryUi
import com.cbgm.sparrow.feature.media.filebrowser.presentation.model.FileBrowserUiEvent
import com.cbgm.sparrow.feature.media.filebrowser.presentation.model.FileBrowserUiState
import com.cbgm.sparrow.feature.media.filebrowser.presentation.model.FilePickerBreadcrumbUi
import com.cbgm.sparrow.feature.media.filebrowser.presentation.model.FilePickerSortModeUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_back
import com.cbgm.sparrow.resources.base_close
import com.cbgm.sparrow.resources.feature_media_file_picker_add_files
import com.cbgm.sparrow.resources.feature_media_file_picker_already_selected
import com.cbgm.sparrow.resources.feature_media_file_picker_empty_folder
import com.cbgm.sparrow.resources.feature_media_file_picker_file_access
import com.cbgm.sparrow.resources.feature_media_file_picker_file_access_body
import com.cbgm.sparrow.resources.feature_media_file_picker_search
import com.cbgm.sparrow.resources.feature_media_file_picker_selected
import com.cbgm.sparrow.resources.feature_media_file_picker_sort
import com.cbgm.sparrow.resources.feature_media_file_picker_sort_name
import com.cbgm.sparrow.resources.feature_media_file_picker_sort_size
import com.cbgm.sparrow.resources.feature_media_file_picker_sort_type
import com.cbgm.sparrow.resources.feature_media_file_picker_title
import org.jetbrains.compose.resources.stringResource

@Composable
fun FileBrowserScreen(
    uiState: FileBrowserUiState,
    onUiEvent: (FileBrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    SparrowLazyScaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { color ->
            FilePickerTopBar(
                containerColor = color,
                uiState = uiState,
                onUiEvent = onUiEvent
            )
        },
        bottomBar = { color ->
            FilePickerBottomBar(
                containerColor = color,
                uiState = uiState,
                onUiEvent = onUiEvent
            )
        }
    ) { innerPadding, listState ->
        when {
            uiState.requiresFileAccess ->
                FileAccessRequired(
                    onUiEvent = onUiEvent,
                    modifier = Modifier.fillMaxSize().padding(innerPadding)
                )

            uiState.isLoading && uiState.entries.isEmpty() ->
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }

            else ->
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = screenListPadding(innerPadding)
                ) {
                    item(key = "breadcrumbs") {
                        Breadcrumbs(
                            breadcrumbs = uiState.breadcrumbs,
                            onUiEvent = onUiEvent
                        )
                    }

                    item(key = "search") {
                        FileSearchField(
                            value = uiState.searchQuery,
                            onUiEvent = onUiEvent
                        )
                    }

                    uiState.errorMessage?.let { message ->
                        item(key = "error") { ErrorMessage(message) }
                    }

                    if (!uiState.isLoading && uiState.entries.isEmpty()) {
                        item(key = "empty") { EmptyFolder() }
                    } else {
                        items(uiState.entries, key = FileBrowserEntryUi::reference) { entry ->
                            FileEntryRow(
                                entry = entry,
                                selected = entry.reference in uiState.selectedReferences,
                                onUiEvent = onUiEvent
                            )
                        }
                    }

                    if (uiState.isLoading) {
                        item(key = "loading") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
        }
    }
}

@Composable
private fun FileAccessRequired(
    onUiEvent: (FileBrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(MaterialTheme.spacing.large),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Folder,
            contentDescription = null,
            modifier = Modifier.size(MaterialTheme.spacing.large + MaterialTheme.spacing.large)
        )
        Text(
            text = stringResource(Res.string.feature_media_file_picker_file_access_body),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(vertical = MaterialTheme.spacing.medium)
        )
        SparrowApprovalButton(
            onClick = { onUiEvent(FileBrowserUiEvent.GrantFileAccessClicked) },
            text = stringResource(Res.string.feature_media_file_picker_file_access),
            fillMaxWidth = false
        )
    }
}

@Composable
private fun Breadcrumbs(
    breadcrumbs: List<FilePickerBreadcrumbUi>,
    onUiEvent: (FileBrowserUiEvent) -> Unit
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.base),
        verticalAlignment = Alignment.CenterVertically
    ) {
        breadcrumbs.forEachIndexed { index, breadcrumb ->
            Text(
                text = breadcrumb.displayName,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (index == breadcrumbs.lastIndex) FontWeight.SemiBold else FontWeight.Normal,
                color =
                    if (index == breadcrumbs.lastIndex) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                modifier =
                    if (index == breadcrumbs.lastIndex) {
                        Modifier
                    } else {
                        Modifier.clickable { onUiEvent(FileBrowserUiEvent.BreadcrumbClicked(breadcrumb.reference)) }
                    }
            )
            if (index < breadcrumbs.lastIndex) {
                Icon(
                    imageVector = SparrowIcons.Chevron,
                    contentDescription = null,
                    modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small)
                )
            }
        }
    }
}

@Composable
private fun FileSearchField(
    value: String,
    onUiEvent: (FileBrowserUiEvent) -> Unit
) {
    SparrowSearchField(
        searchQuery = value,
        onSearchQueryChanged = { query -> onUiEvent(FileBrowserUiEvent.SearchChanged(query)) },
        onClear = { onUiEvent(FileBrowserUiEvent.SearchCleared) },
        placeholder = stringResource(Res.string.feature_media_file_picker_search),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small)
    )
}

@Composable
private fun FileEntryRow(
    entry: FileBrowserEntryUi,
    selected: Boolean,
    onUiEvent: (FileBrowserUiEvent) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = MaterialTheme.spacing.micro),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.background
    ) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            headlineContent = {
                Text(
                    text = entry.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            supportingContent = {
                when {
                    entry.isBlocked -> Text(stringResource(Res.string.feature_media_file_picker_already_selected))
                    entry.isDirectory -> Unit
                    else -> FileMetadata(entry)
                }
            },
            leadingContent = {
                Icon(
                    imageVector = entry.kind.icon(),
                    contentDescription = null
                )
            },
            trailingContent = {
                if (entry.isDirectory) {
                    Icon(SparrowIcons.Chevron, contentDescription = null)
                } else {
                    Icon(
                        imageVector =
                            if (selected || entry.isBlocked) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.RadioButtonUnchecked
                            },
                        contentDescription = null,
                        tint =
                            if (selected || entry.isBlocked) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                    )
                }
            },
            modifier =
                Modifier.clickable(
                    enabled = entry.isDirectory || !entry.isBlocked,
                    onClick = { onUiEvent(FileBrowserUiEvent.EntryClicked(entry.reference)) }
                )
        )
    }
}

@Composable
private fun FileMetadata(entry: FileBrowserEntryUi) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        entry.typeText?.let { type -> Text(type) }
        if (entry.typeText != null && entry.sizeText != null) Text(" · ")
        entry.sizeText?.let { size -> Text(size) }
    }
}

@Composable
private fun EmptyFolder() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.large),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(MaterialTheme.spacing.large * 2)
        )
        Text(
            text = stringResource(Res.string.feature_media_file_picker_empty_folder),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = MaterialTheme.spacing.base)
        )
    }
}

@Composable
private fun ErrorMessage(message: String) {
    Text(
        text = message,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilePickerTopBar(
    containerColor: Color,
    uiState: FileBrowserUiState,
    onUiEvent: (FileBrowserUiEvent) -> Unit
) {
    var showSortMenu by remember { mutableStateOf(false) }
    SparrowTopBar(
        containerColor = containerColor,
        title = {
            Text(
                text =
                    uiState.currentDirectoryName.ifBlank {
                        stringResource(Res.string.feature_media_file_picker_title)
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            IconButton(onClick = { onUiEvent(FileBrowserUiEvent.BackClicked) }) {
                Icon(
                    imageVector = SparrowIcons.ArrowBack,
                    contentDescription = stringResource(Res.string.base_back)
                )
            }
        },
        actions = {
            IconButton(onClick = { onUiEvent(FileBrowserUiEvent.CloseClicked) }) {
                Icon(
                    imageVector = SparrowIcons.Close,
                    contentDescription = stringResource(Res.string.base_close)
                )
            }
            if (!uiState.requiresFileAccess) {
                IconButton(onClick = { onUiEvent(FileBrowserUiEvent.SortDirectionToggled) }) {
                    Icon(
                        imageVector =
                            if (uiState.sortAscending) {
                                Icons.Default.ArrowUpward
                            } else {
                                Icons.Default.ArrowDownward
                            },
                        contentDescription = stringResource(Res.string.feature_media_file_picker_sort)
                    )
                }
                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(
                            imageVector = SparrowIcons.More,
                            contentDescription = stringResource(Res.string.feature_media_file_picker_sort)
                        )
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        SortItem(
                            title = stringResource(Res.string.feature_media_file_picker_sort_name),
                            selected = uiState.sortMode == FilePickerSortModeUi.NAME,
                            onClick = {
                                showSortMenu = false
                                onUiEvent(FileBrowserUiEvent.SortSelected(FilePickerSortModeUi.NAME))
                            }
                        )
                        SortItem(
                            title = stringResource(Res.string.feature_media_file_picker_sort_size),
                            selected = uiState.sortMode == FilePickerSortModeUi.SIZE,
                            onClick = {
                                showSortMenu = false
                                onUiEvent(FileBrowserUiEvent.SortSelected(FilePickerSortModeUi.SIZE))
                            }
                        )
                        SortItem(
                            title = stringResource(Res.string.feature_media_file_picker_sort_type),
                            selected = uiState.sortMode == FilePickerSortModeUi.TYPE,
                            onClick = {
                                showSortMenu = false
                                onUiEvent(FileBrowserUiEvent.SortSelected(FilePickerSortModeUi.TYPE))
                            }
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun SortItem(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selected) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(MaterialTheme.spacing.base))
                }
                Text(title)
            }
        },
        onClick = onClick
    )
}

@Composable
private fun FilePickerBottomBar(
    containerColor: Color,
    uiState: FileBrowserUiState,
    onUiEvent: (FileBrowserUiEvent) -> Unit
) {
    if (uiState.requiresFileAccess || uiState.selectionCapacity <= 0) return
    Surface(
        color = containerColor,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = MaterialTheme.spacing.medium,
                        vertical = MaterialTheme.spacing.base
                    ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text =
                    stringResource(
                        Res.string.feature_media_file_picker_selected,
                        uiState.selectedCount,
                        uiState.selectionCapacity
                    ),
                style = MaterialTheme.typography.bodyMedium
            )
            SparrowApprovalButton(
                onClick = { onUiEvent(FileBrowserUiEvent.ConfirmClicked) },
                enabled = uiState.canConfirm,
                fillMaxWidth = false,
                content = {
                    if (uiState.isConfirming) {
                        CircularProgressIndicator(modifier = Modifier.size(MaterialTheme.spacing.medium))
                    } else {
                        Text(stringResource(Res.string.feature_media_file_picker_add_files))
                    }
                }
            )
        }
    }
}

private fun FileBrowserEntryKindUi.icon(): ImageVector =
    when (this) {
        FileBrowserEntryKindUi.DIRECTORY -> Icons.Default.Folder
        FileBrowserEntryKindUi.IMAGE -> Icons.Default.Image
        FileBrowserEntryKindUi.VIDEO -> Icons.Default.Movie
        FileBrowserEntryKindUi.AUDIO -> Icons.Default.AudioFile
        FileBrowserEntryKindUi.PDF -> Icons.Default.PictureAsPdf
        FileBrowserEntryKindUi.TEXT -> Icons.Default.Description
        FileBrowserEntryKindUi.ARCHIVE -> Icons.Default.Archive
        FileBrowserEntryKindUi.OTHER -> Icons.AutoMirrored.Filled.InsertDriveFile
    }
