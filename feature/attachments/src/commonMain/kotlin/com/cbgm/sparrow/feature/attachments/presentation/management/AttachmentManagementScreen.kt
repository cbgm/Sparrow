package com.cbgm.sparrow.feature.attachments.presentation.management

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.cbgm.sparrow.core.base.messagepart.ui.model.FileUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.ImageUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.MessagePartUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.VideoUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.VoiceUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.partsOf
import com.cbgm.sparrow.core.ui.component.SparrowAlertDialog
import com.cbgm.sparrow.core.ui.component.SparrowDateRangeDialog
import com.cbgm.sparrow.core.ui.component.SparrowDialogAction
import com.cbgm.sparrow.core.ui.component.SparrowLink
import com.cbgm.sparrow.core.ui.component.SparrowStaticScaffold
import com.cbgm.sparrow.core.ui.component.SparrowTabs
import com.cbgm.sparrow.core.ui.component.SparrowTopBar
import com.cbgm.sparrow.core.ui.component.screenHorizontalPadding
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.Alpha
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.FunctionalColors
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.divider
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.core.util.format.toReadableByteSize
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.core.util.time.formatDate
import com.cbgm.sparrow.core.util.time.formatMessageTime
import com.cbgm.sparrow.core.util.time.localEpochDay
import com.cbgm.sparrow.feature.attachments.presentation.component.rememberLocalFileUiState
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentDateRange
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentManagementTab
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentManagementUiEvent
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentManagementUiState
import com.cbgm.sparrow.feature.attachments.presentation.management.model.AttachmentTimeSpan
import com.cbgm.sparrow.feature.attachments.presentation.mapper.toMediaItemUi
import com.cbgm.sparrow.feature.attachments.presentation.model.AttachmentUiState
import com.cbgm.sparrow.feature.media.presentation.component.MediaThumbnail
import com.cbgm.sparrow.feature.media.presentation.component.MediaViewer
import com.cbgm.sparrow.feature.media.presentation.model.MediaItemUi
import com.cbgm.sparrow.feature.media.presentation.model.MediaTypeUi
import com.cbgm.sparrow.feature.voice.presentation.message.VoiceMessageListItem
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_cancel
import com.cbgm.sparrow.resources.feature_attachments_delete_confirm
import com.cbgm.sparrow.resources.feature_attachments_delete_description
import com.cbgm.sparrow.resources.feature_attachments_delete_title
import com.cbgm.sparrow.resources.feature_attachments_deselect_all
import com.cbgm.sparrow.resources.feature_attachments_empty_period
import com.cbgm.sparrow.resources.feature_attachments_empty_tab
import com.cbgm.sparrow.resources.feature_attachments_files
import com.cbgm.sparrow.resources.feature_attachments_media
import com.cbgm.sparrow.resources.feature_attachments_media_and_files
import com.cbgm.sparrow.resources.feature_attachments_select_all
import com.cbgm.sparrow.resources.feature_attachments_selected_count
import com.cbgm.sparrow.resources.feature_attachments_show_all
import com.cbgm.sparrow.resources.feature_attachments_time_all
import com.cbgm.sparrow.resources.feature_attachments_time_custom
import com.cbgm.sparrow.resources.feature_attachments_time_filter
import com.cbgm.sparrow.resources.feature_attachments_time_month
import com.cbgm.sparrow.resources.feature_attachments_time_pick_apply
import com.cbgm.sparrow.resources.feature_attachments_time_pick_title
import com.cbgm.sparrow.resources.feature_attachments_time_week
import com.cbgm.sparrow.resources.feature_attachments_time_year
import com.cbgm.sparrow.resources.feature_attachments_voice
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.lazy.grid.items as gridItems

@Composable
fun AttachmentManagementScreen(
    uiState: AttachmentManagementUiState,
    onUiEvent: (AttachmentManagementUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val mediaItems = remember(uiState.attachments) {
        uiState.attachments.filter(AttachmentManagementTab.MEDIA::contains)
    }
    val fileItems = remember(uiState.attachments) {
        uiState.attachments.partsOf(FileUi::class)
    }
    val voiceItems = remember(uiState.attachments) {
        uiState.attachments.partsOf(VoiceUi::class)
    }
    val onAttachmentClick = remember(onUiEvent) {
        { id: String -> onUiEvent(AttachmentManagementUiEvent.AttachmentClicked(id)) }
    }

    val currentSelectedIds = rememberUpdatedState(uiState.selectedIds)
    val currentSelectionMode = rememberUpdatedState(uiState.isSelectionMode)

    SparrowStaticScaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AttachmentManagementTopBar(
                isSelectionMode = uiState.isSelectionMode,
                selectedCount = uiState.selectedIds.size,
                isDeleting = uiState.isDeleting,
                hasAttachments = uiState.hasAttachments,
                canSelectAll = uiState.tabAttachments.isNotEmpty(),
                isAllTabSelected = uiState.isAllTabSelected,
                timeSpan = uiState.timeSpan,
                onUiEvent = onUiEvent
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize()
                .padding(
                    top = innerPadding.calculateTopPadding() + MaterialTheme.spacing.screenPadding,
                    bottom = innerPadding.calculateBottomPadding() + MaterialTheme.spacing.small
                )
        ) {
            AttachmentManagementBody(
                mediaItems = mediaItems,
                fileItems = fileItems,
                voiceItems = voiceItems,
                createdAtById = uiState.createdAtById,
                selectedTab = uiState.selectedTab,
                timeSpan = uiState.timeSpan,
                customRange = uiState.customRange,
                selectedIds = currentSelectedIds,
                isSelectionMode = currentSelectionMode,
                bottomPadding = innerPadding.calculateBottomPadding(),
                onUiEvent = onUiEvent,
                onAttachmentClick = onAttachmentClick
            )
        }
    }

    AttachmentDeleteConfirmation(
        visible = uiState.showDeleteConfirmation,
        onUiEvent = onUiEvent
    )
    AttachmentDateRangeDialog(
        visible = uiState.showDateRangePicker,
        initialRange = uiState.customRange,
        onUiEvent = onUiEvent
    )
    AttachmentManagementViewer(
        viewerId = uiState.viewerAttachmentId,
        mediaItems = mediaItems,
        onUiEvent = onUiEvent
    )
}

@Composable
private fun AttachmentManagementBody(
    mediaItems: List<MessagePartUi>,
    fileItems: List<FileUi>,
    voiceItems: List<VoiceUi>,
    createdAtById: Map<String, Long>,
    selectedTab: AttachmentManagementTab,
    timeSpan: AttachmentTimeSpan,
    customRange: AttachmentDateRange?,
    selectedIds: State<Set<String>>,
    isSelectionMode: State<Boolean>,
    bottomPadding: Dp,
    onUiEvent: (AttachmentManagementUiEvent) -> Unit,
    onAttachmentClick: (String) -> Unit
) {
    AttachmentTabs(
        selectedTab = selectedTab,
        onTabSelected = { selected -> onUiEvent(AttachmentManagementUiEvent.TabSelected(selected)) }
    )
    if (timeSpan != AttachmentTimeSpan.ALL) {
        AttachmentTimeSpanHint(
            timeSpan = timeSpan,
            customRange = customRange,
            onUiEvent = onUiEvent
        )
    }
    val isTabEmpty = when (selectedTab) {
        AttachmentManagementTab.MEDIA -> mediaItems.isEmpty()
        AttachmentManagementTab.FILES -> fileItems.isEmpty()
        AttachmentManagementTab.VOICE -> voiceItems.isEmpty()
    }
    if (isTabEmpty) {
        AttachmentEmptyTab(isFiltered = timeSpan != AttachmentTimeSpan.ALL)
        return
    }
    when (selectedTab) {
        AttachmentManagementTab.MEDIA -> MediaGrid(
            attachments = mediaItems,
            selectedIds = selectedIds,
            isSelectionMode = isSelectionMode,
            onClick = onAttachmentClick
        )

        AttachmentManagementTab.FILES -> FileList(
            attachments = fileItems,
            createdAtById = createdAtById,
            selectedIds = selectedIds,
            isSelectionMode = isSelectionMode,
            bottomPadding = bottomPadding,
            onClick = onAttachmentClick
        )

        AttachmentManagementTab.VOICE -> VoiceList(
            attachments = voiceItems,
            createdAtById = createdAtById,
            selectedIds = selectedIds,
            isSelectionMode = isSelectionMode,
            bottomPadding = bottomPadding,
            onClick = onAttachmentClick
        )
    }
}

/** A filter icon with a dot while a period is active; the menu offers the periods. */
@Composable
private fun AttachmentTimeSpanMenu(
    timeSpan: AttachmentTimeSpan,
    onUiEvent: (AttachmentManagementUiEvent) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        IconButton(onClick = { expanded = true }) {
            BadgedBox(
                badge = {
                    if (timeSpan != AttachmentTimeSpan.ALL) Badge(containerColor = MaterialTheme.colorScheme.primary)
                }
            ) {
                Icon(
                    imageVector = SparrowIcons.Filter,
                    contentDescription = stringResource(Res.string.feature_attachments_time_filter)
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            AttachmentTimeSpan.entries.forEach { option ->
                val selected = option == timeSpan
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.label(),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    trailingIcon = {
                        if (selected) {
                            Icon(
                                imageVector = SparrowIcons.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onUiEvent(AttachmentManagementUiEvent.TimeSpanSelected(option))
                    }
                )
            }
        }
    }
}

/** One quiet line above the list naming the active period, with a way back to everything. */
@Composable
private fun AttachmentTimeSpanHint(
    timeSpan: AttachmentTimeSpan,
    customRange: AttachmentDateRange?,
    onUiEvent: (AttachmentManagementUiEvent) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(screenHorizontalPadding()).padding(top = MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (timeSpan == AttachmentTimeSpan.CUSTOM) customRange?.toLabel() ?: timeSpan.label() else timeSpan.label(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        SparrowLink(
            text = stringResource(Res.string.feature_attachments_show_all),
            onClick = { onUiEvent(AttachmentManagementUiEvent.TimeSpanSelected(AttachmentTimeSpan.ALL)) }
        )
    }
}

@Composable
private fun AttachmentTimeSpan.label(): String =
    stringResource(
        when (this) {
            AttachmentTimeSpan.ALL -> Res.string.feature_attachments_time_all
            AttachmentTimeSpan.WEEK -> Res.string.feature_attachments_time_week
            AttachmentTimeSpan.MONTH -> Res.string.feature_attachments_time_month
            AttachmentTimeSpan.YEAR -> Res.string.feature_attachments_time_year
            AttachmentTimeSpan.CUSTOM -> Res.string.feature_attachments_time_custom
        }
    )

/** The picker reports midnight UTC; noon UTC formats as that calendar day in almost every time zone. */
private fun AttachmentDateRange.toLabel(): String {
    val start = formatDate(startUtcDayMilliseconds + HALF_DAY_MILLISECONDS)
    val end = formatDate(endUtcDayMilliseconds + HALF_DAY_MILLISECONDS)
    return if (start == end) start else "$start – $end"
}

private const val HALF_DAY_MILLISECONDS = 43_200_000L
private const val DAY_MILLISECONDS = 86_400_000L

@Composable
private fun AttachmentDateRangeDialog(
    visible: Boolean,
    initialRange: AttachmentDateRange?,
    onUiEvent: (AttachmentManagementUiEvent) -> Unit
) {
    if (!visible) return

    val today = remember { localEpochDay(SystemClock.nowEpochMilliseconds()) }
    SparrowDateRangeDialog(
        isVisible = true,
        title = stringResource(Res.string.feature_attachments_time_pick_title),
        confirmText = stringResource(Res.string.feature_attachments_time_pick_apply),
        lastSelectableEpochDay = today,
        initialStartEpochDay = initialRange?.startUtcDayMilliseconds?.floorDiv(DAY_MILLISECONDS),
        initialEndEpochDay = initialRange?.endUtcDayMilliseconds?.floorDiv(DAY_MILLISECONDS),
        onConfirm = { start, end ->
            onUiEvent(
                AttachmentManagementUiEvent.CustomRangeSelected(
                    AttachmentDateRange(
                        startUtcDayMilliseconds = start * DAY_MILLISECONDS,
                        endUtcDayMilliseconds = end * DAY_MILLISECONDS
                    )
                )
            )
        },
        onDismissRequest = { onUiEvent(AttachmentManagementUiEvent.CustomRangeDismissed) }
    )
}

@Composable
private fun AttachmentEmptyTab(isFiltered: Boolean) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(
                if (isFiltered) Res.string.feature_attachments_empty_period else Res.string.feature_attachments_empty_tab
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AttachmentDeleteConfirmation(
    visible: Boolean,
    onUiEvent: (AttachmentManagementUiEvent) -> Unit
) {
    SparrowAlertDialog(
        isVisible = visible,
        onDismissRequest = { onUiEvent(AttachmentManagementUiEvent.DeleteDismissed) },
        title = stringResource(Res.string.feature_attachments_delete_title),
        text = { Text(stringResource(Res.string.feature_attachments_delete_description)) },
        confirmButton = {
            SparrowDialogAction(
                onClick = { onUiEvent(AttachmentManagementUiEvent.DeleteConfirmed) },
                text = stringResource(Res.string.feature_attachments_delete_confirm)
            )
        },
        dismissButton = {
            SparrowDialogAction(
                onClick = { onUiEvent(AttachmentManagementUiEvent.DeleteDismissed) },
                text = stringResource(Res.string.base_cancel),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

@Composable
private fun AttachmentManagementViewer(
    viewerId: String?,
    mediaItems: List<MessagePartUi>,
    onUiEvent: (AttachmentManagementUiEvent) -> Unit
) {
    val selectedIndex = mediaItems.indexOfFirst { part -> part.id == viewerId }
    if (selectedIndex < 0) return

    val mediaLabel = stringResource(Res.string.feature_attachments_media)
    val media = remember(mediaItems) { mediaItems.map(MessagePartUi::toMediaItemUi) }

    MediaViewer(
        media = media,
        initialIndex = selectedIndex,
        onDismiss = { onUiEvent(AttachmentManagementUiEvent.ViewerDismissed) },
        localFilePathOf = MediaItemUi::localFilePath,
        title = { currentIndex, total -> "$mediaLabel ${currentIndex + 1}/$total" }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttachmentManagementTopBar(
    isSelectionMode: Boolean,
    selectedCount: Int,
    isDeleting: Boolean,
    hasAttachments: Boolean,
    canSelectAll: Boolean,
    isAllTabSelected: Boolean,
    timeSpan: AttachmentTimeSpan,
    onUiEvent: (AttachmentManagementUiEvent) -> Unit
) {
    SparrowTopBar(
        title = {
            Text(
                text = if (isSelectionMode) {
                    stringResource(Res.string.feature_attachments_selected_count, selectedCount)
                } else {
                    stringResource(Res.string.feature_attachments_media_and_files)
                }
            )
        },
        navigationIcon = {
            IconButton(onClick = { onUiEvent(AttachmentManagementUiEvent.BackClicked) }) {
                Icon(imageVector = SparrowIcons.ArrowBack, contentDescription = null)
            }
        },
        actions = {
            if (isSelectionMode) {
                IconButton(
                    onClick = { onUiEvent(AttachmentManagementUiEvent.SelectAllClicked) },
                    enabled = canSelectAll && !isDeleting
                ) {
                    Icon(
                        imageVector = if (isAllTabSelected) SparrowIcons.Deselect else SparrowIcons.SelectAll,
                        contentDescription = stringResource(
                            if (isAllTabSelected) {
                                Res.string.feature_attachments_deselect_all
                            } else {
                                Res.string.feature_attachments_select_all
                            }
                        )
                    )
                }
                IconButton(
                    onClick = { onUiEvent(AttachmentManagementUiEvent.DeleteSelectedClicked) },
                    enabled = selectedCount > 0 && !isDeleting
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(modifier = Modifier.size(MaterialTheme.spacing.medium))
                    } else {
                        Icon(imageVector = SparrowIcons.Delete, contentDescription = null)
                    }
                }
                IconButton(
                    onClick = { onUiEvent(AttachmentManagementUiEvent.SelectionCleared) },
                    enabled = !isDeleting
                ) {
                    Icon(imageVector = SparrowIcons.Close, contentDescription = null)
                }
            } else {
                AttachmentTimeSpanMenu(timeSpan = timeSpan, onUiEvent = onUiEvent)
                IconButton(
                    onClick = { onUiEvent(AttachmentManagementUiEvent.SelectionStarted) },
                    enabled = hasAttachments
                ) {
                    Icon(imageVector = SparrowIcons.SelectAll, contentDescription = null)
                }
            }
        }
    )
}

@Composable
private fun AttachmentTabs(
    selectedTab: AttachmentManagementTab,
    onTabSelected: (AttachmentManagementTab) -> Unit
) {
    val tabs = AttachmentManagementTab.entries
    SparrowTabs(
        labels = listOf(
            stringResource(Res.string.feature_attachments_media),
            stringResource(Res.string.feature_attachments_files),
            stringResource(Res.string.feature_attachments_voice)
        ),
        selectedIndex = tabs.indexOf(selectedTab),
        onSelect = { index -> onTabSelected(tabs[index]) },
        isFullUnderLine = true,
        modifier = Modifier.padding(screenHorizontalPadding())
    )
}

@Composable
private fun MediaGrid(
    attachments: List<MessagePartUi>,
    selectedIds: State<Set<String>>,
    isSelectionMode: State<Boolean>,
    onClick: (String) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        horizontalArrangement = Arrangement.spacedBy(Dimens.MediaGrid.gap),
        verticalArrangement = Arrangement.spacedBy(Dimens.MediaGrid.gap),
        modifier = Modifier.fillMaxSize().padding(screenHorizontalPadding())
    ) {
        gridItems(attachments, key = { attachment -> attachment.id }) { attachment ->
            SelectableGridItem(
                onClick = remember(onClick, attachment.id) { { onClick(attachment.id) } },
                attachment = attachment,
                selectionIds = selectedIds,
                selectionMode = isSelectionMode
            )
        }
    }
}

@Composable
private fun SelectableGridItem(
    onClick: () -> Unit,
    attachment: MessagePartUi,
    selectionIds: State<Set<String>>,
    selectionMode: State<Boolean>
) {
    val isSelectionMode = selectionMode.value
    val selected = isSelectionMode && attachment.id in selectionIds.value
    GridItem(
        onClick = onClick,
        attachment = attachment,
        selected = selected,
        isSelectionMode = isSelectionMode
    )
}

@Composable
private fun GridItem(
    onClick: () -> Unit,
    attachment: MessagePartUi,
    selected: Boolean,
    isSelectionMode: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AttachmentGridThumbnail(attachment)
            AttachmentSelectionIndicator(
                selected = selected,
                isSelectionMode = isSelectionMode,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

@Composable
private fun AttachmentGridThumbnail(
    attachment: MessagePartUi
) {
    val media = attachment.toMediaItemUi()
    val localFilePath = media.localFilePath

    Box(modifier = Modifier.fillMaxWidth()) {
        if (localFilePath != null) {
            MediaThumbnail(
                media = media,
                localFilePath = localFilePath,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        if (media.type == MediaTypeUi.VIDEO) {
            Surface(
                modifier = Modifier.align(Alignment.Center),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.padding(MaterialTheme.spacing.base),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun AttachmentSelectionIndicator(
    selected: Boolean,
    isSelectionMode: Boolean,
    modifier: Modifier = Modifier
) {
    if (!isSelectionMode) return

    if (selected) {
        Box(
            modifier = modifier
                .background(FunctionalColors.MediaBackground.copy(alpha = Alpha.Disabled))
                .padding(MaterialTheme.spacing.micro)
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.TopEnd).padding(MaterialTheme.spacing.micro)
            )
        }
    } else {
        Box(
            modifier = modifier.padding(MaterialTheme.spacing.micro)
        ) {
            Icon(
                imageVector = Icons.Default.RadioButtonUnchecked,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(MaterialTheme.spacing.micro)
            )
        }
    }
}

@Composable
private fun FileList(
    attachments: List<FileUi>,
    createdAtById: Map<String, Long>,
    selectedIds: State<Set<String>>,
    isSelectionMode: State<Boolean>,
    bottomPadding: Dp,
    onClick: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = MaterialTheme.spacing.base,
            bottom = bottomPadding + MaterialTheme.spacing.screenPadding
        )
    ) {
        if (attachments.isNotEmpty()) {
            itemsIndexed(
                items = attachments,
                key = { _, attachment -> attachment.id }
            ) { index, attachment ->
                SelectableAttachmentFileRow(
                    attachment = attachment,
                    createdAtEpochMilliseconds = createdAtById[attachment.id],
                    selectionIds = selectedIds,
                    selectionMode = isSelectionMode,
                    onClick = remember(onClick, attachment.id) {
                        {
                            onClick(
                                attachment.id
                            )
                        }
                    }
                )
                if (index < attachments.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = MaterialTheme.spacing.screenPadding + MaterialTheme.spacing.listDividerStart),
                        thickness = Dimens.Base.dividerThickness,
                        color = MaterialTheme.colorScheme.divider
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectableAttachmentFileRow(
    attachment: FileUi,
    createdAtEpochMilliseconds: Long?,
    selectionIds: State<Set<String>>,
    selectionMode: State<Boolean>,
    onClick: () -> Unit
) {
    val isSelectionMode = selectionMode.value
    val selected = isSelectionMode && attachment.id in selectionIds.value
    AttachmentFileRow(
        attachment = attachment,
        createdAtEpochMilliseconds = createdAtEpochMilliseconds,
        selected = selected,
        isSelectionMode = isSelectionMode,
        onClick = onClick
    )
}

@Composable
private fun AttachmentFileRow(
    attachment: FileUi,
    createdAtEpochMilliseconds: Long?,
    selected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(screenHorizontalPadding())
            .padding(vertical = MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Description,
            contentDescription = null,
            modifier = Modifier.size(Dimens.SettingsScreen.primaryIconSize),
            tint = MaterialTheme.colorScheme.outline
        )
        Spacer(Modifier.size(MaterialTheme.spacing.small))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = attachment.fileName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(
                    attachment.byteSize.toReadableByteSize(),
                    createdAtEpochMilliseconds?.let(::formatDate)
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AttachmentFileSelectionIndicator(selected = selected, isSelectionMode = isSelectionMode)
    }
}

@Composable
private fun VoiceList(
    attachments: List<VoiceUi>,
    createdAtById: Map<String, Long>,
    selectedIds: State<Set<String>>,
    isSelectionMode: State<Boolean>,
    bottomPadding: Dp,
    onClick: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = MaterialTheme.spacing.small,
            bottom = bottomPadding + MaterialTheme.spacing.screenPadding
        )
    ) {
        itemsIndexed(
            items = attachments,
            key = { _, attachment -> attachment.id }
        ) { index, attachment ->
            val selectionMode = isSelectionMode.value
            VoiceRow(
                attachment = attachment,
                title = createdAtById[attachment.id]?.let { createdAt ->
                    "${formatDate(createdAt)} · ${formatMessageTime(createdAt)}"
                }.orEmpty(),
                selected = selectionMode && attachment.id in selectedIds.value,
                isSelectionMode = selectionMode,
                onClick = remember(onClick, attachment.id) { { onClick(attachment.id) } }
            )
            if (index < attachments.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = MaterialTheme.spacing.screenPadding + MaterialTheme.spacing.listDividerStart),
                    thickness = Dimens.Base.dividerThickness,
                    color = MaterialTheme.colorScheme.divider
                )
            }
        }
    }
}

/** In selection mode a tap selects the row instead of reaching the player. */
@Composable
private fun VoiceRow(
    attachment: VoiceUi,
    title: String,
    selected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(screenHorizontalPadding()).padding(vertical = MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            val fileState = rememberLocalFileUiState(attachment)
            VoiceMessageListItem(
                part = attachment.copy(localFilePath = (fileState as? AttachmentUiState.Ready)?.value ?: attachment.localFilePath),
                title = title
            )
            if (isSelectionMode) {
                Box(modifier = Modifier.matchParentSize().clickable(onClick = onClick))
            }
        }
        if (isSelectionMode) {
            Spacer(Modifier.size(MaterialTheme.spacing.small))
            Box(modifier = Modifier.clickable(onClick = onClick)) {
                AttachmentFileSelectionIndicator(selected = selected, isSelectionMode = true)
            }
        }
    }
}

@Composable
private fun AttachmentFileSelectionIndicator(
    selected: Boolean,
    isSelectionMode: Boolean
) {
    if (!isSelectionMode) return

    if (selected) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
    } else {
        Icon(
            imageVector = Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline
        )
    }
}

@Preview
@Composable
private fun AttachmentManagementScreenPreview() {
    SparrowTheme {
        AttachmentManagementScreen(
            uiState = previewAttachmentManagementUiState(),
            onUiEvent = {}
        )
    }
}

@Preview
@Composable
private fun AttachmentManagementSelectionPreview() {
    SparrowTheme {
        AttachmentManagementScreen(
            uiState = previewAttachmentManagementUiState().copy(
                isSelectionMode = true,
                selectedIds = setOf("preview-image")
            ),
            onUiEvent = {}
        )
    }
}

@Preview
@Composable
private fun AttachmentTabsPreview() {
    SparrowTheme {
        AttachmentTabs(
            selectedTab = AttachmentManagementTab.MEDIA,
            onTabSelected = {}
        )
    }
}

private fun previewAttachmentManagementUiState(): AttachmentManagementUiState =
    AttachmentManagementUiState(
        attachments =
            listOf(
                ImageUi(
                    id = "preview-image",
                    mimeType = "image/jpeg",
                    byteSize = 0
                ),
                VideoUi(
                    id = "preview-video",
                    mimeType = "video/mp4",
                    byteSize = 0,
                    durationMilliseconds = 42_000
                ),
                FileUi(
                    id = "preview-file",
                    mimeType = "application/pdf",
                    byteSize = 240_000,
                    fileName = "document.pdf"
                ),
                VoiceUi(
                    id = "preview-voice",
                    mimeType = "audio/mp4",
                    byteSize = 12_000,
                    durationMilliseconds = 9_000
                )
            ),
        createdAtById = mapOf("preview-file" to 1_765_000_000_000L, "preview-voice" to 1_765_000_000_000L)
    )
