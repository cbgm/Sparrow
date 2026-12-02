package com.cbgm.sparrow.feature.chats.presentation.common.header.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.base.messagepart.ui.model.ContactUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.FileUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.ImageUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.ImageVideoUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.LocationUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.TextUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.VideoUi
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.FunctionalColors
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.attachments.domain.model.CurrentLocation
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import com.cbgm.sparrow.feature.attachments.presentation.component.rememberContactUiState
import com.cbgm.sparrow.feature.attachments.presentation.component.rememberLocalFileUiState
import com.cbgm.sparrow.feature.attachments.presentation.component.rememberLocationUiState
import com.cbgm.sparrow.feature.attachments.presentation.mapper.toMediaItemUi
import com.cbgm.sparrow.feature.attachments.presentation.model.AttachmentUiState
import com.cbgm.sparrow.feature.chats.presentation.common.history.component.OpenFileEffect
import com.cbgm.sparrow.feature.media.device.rememberFileOpener
import com.cbgm.sparrow.feature.media.presentation.component.MediaThumbnail
import com.cbgm.sparrow.feature.media.util.toReadableByteSize
import com.cbgm.sparrow.feature.safety.presentation.component.MessageSafetyWarning
import com.cbgm.sparrow.feature.safety.presentation.details.model.MessageSafetyWarningUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.fake_location_map
import com.cbgm.sparrow.resources.feature_chats_contact_unavailable
import com.cbgm.sparrow.resources.feature_chats_location
import com.cbgm.sparrow.resources.feature_chats_location_unavailable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/*
 * The parts of a pinned message as the pin sheet shows them: directly on the sheet, never as a chat bubble. Each part
 * does its own action when tapped, so it works from the pin alone, also on a device that never got the message.
 */

/** The pinned text, selectable, with the message's safety warning below it. */
@Composable
internal fun PinnedText(
    text: TextUi,
    safetyWarning: MessageSafetyWarningUi?
) {
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.base)) {
        SelectionContainer {
            Text(
                text = text.text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (text.isContentFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
        }
        safetyWarning?.let { warning ->
            MessageSafetyWarning(warning = warning, onClick = {})
        }
    }
}

/** Pictures and videos in a two-column grid across the sheet; after [MAX_MEDIA_TILES] the last tile says how many more. */
@Composable
internal fun PinnedMediaGrid(
    media: List<ImageVideoUi>,
    onMediaClick: (String) -> Unit
) {
    val shown = media.take(MAX_MEDIA_TILES)
    val hiddenCount = media.size - shown.size
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.MediaGrid.gap)) {
        shown.chunked(MEDIA_COLUMNS).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.MediaGrid.gap)) {
                row.forEachIndexed { columnIndex, item ->
                    val isLastTile = rowIndex * MEDIA_COLUMNS + columnIndex == shown.lastIndex
                    PinnedMediaTile(
                        item = item,
                        hiddenCount = if (isLastTile) hiddenCount else 0,
                        onClick = { onMediaClick(item.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size < MEDIA_COLUMNS && shown.size > 1) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PinnedMediaTile(
    item: ImageVideoUi,
    hiddenCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state = rememberLocalFileUiState(item)
    val localFilePath = (state as? AttachmentUiState.Ready)?.value
    Box(
        modifier =
            modifier
                .aspectRatio(MEDIA_TILE_ASPECT_RATIO)
                .clip(MaterialTheme.shapes.medium)
                .background(FunctionalColors.MediaBackground)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (localFilePath != null) {
            MediaThumbnail(
                media = item.toMediaItemUi(),
                localFilePath = localFilePath,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        if (state is AttachmentUiState.Idle || state is AttachmentUiState.Loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(Dimens.MessageAttachment.loadingIndicatorSize),
                strokeWidth = Dimens.Base.progressIndicatorStrokeWidth
            )
        }
        if (item is VideoUi) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(Dimens.Media.playIconSize),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        if (hiddenCount > 0) {
            Box(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = MORE_SCRIM_ALPHA)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+$hiddenCount",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.inverseOnSurface
                )
            }
        }
    }
}

/** One file per row: type tile, name and size; a tap loads and opens it. */
@Composable
internal fun PinnedFiles(files: List<FileUi>) {
    val opener = rememberFileOpener()
    var openingFileId by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.base)) {
        files.forEach { file ->
            val isOpening = openingFileId == file.id
            OpenFileEffect(attachment = file, opener = opener, isOpening = isOpening, onOpened = { openingFileId = null })
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(enabled = !isOpening) { openingFileId = file.id },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(Dimens.PinnedMessageSheet.fileIconWidth, Dimens.PinnedMessageSheet.fileIconHeight)
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.MessageAttachment.filePreviewIconSize),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.fileName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = file.byteSize.toReadableByteSize(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isOpening) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Dimens.MessageAttachment.filePreviewIconSize),
                        strokeWidth = Dimens.Base.progressIndicatorStrokeWidth
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** Avatar, name and number; a tap offers to add the contact. */
@Composable
internal fun PinnedContact(
    contact: ContactUi,
    onContactClick: (SharedContact) -> Unit
) {
    val state = rememberContactUiState(contact)
    when (state) {
        is AttachmentUiState.Ready -> PinnedContactRow(contact = state.value, onClick = { onContactClick(state.value) })
        is AttachmentUiState.Error -> UnavailablePart(Res.string.feature_chats_contact_unavailable)
        else -> LoadingPart()
    }
}

@Composable
private fun PinnedContactRow(
    contact: SharedContact,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)
    ) {
        Box(
            modifier =
                Modifier
                    .size(Dimens.PinnedMessageSheet.contactAvatarSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = contact.initial(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            contact.displayName?.takeIf(String::isNotBlank)?.let { name ->
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = contact.phoneNumber,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Default.PersonAdd,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

/** A map preview across the sheet with the place below it; a tap opens it in a maps app. */
@Composable
internal fun PinnedLocation(
    location: LocationUi,
    onClick: () -> Unit
) {
    val state = rememberLocationUiState(location)
    when (state) {
        is AttachmentUiState.Ready -> PinnedLocationContent(location = state.value, onClick = onClick)
        is AttachmentUiState.Error -> UnavailablePart(Res.string.feature_chats_location_unavailable)
        else -> LoadingPart()
    }
}

@Composable
private fun PinnedLocationContent(
    location: CurrentLocation,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.base)
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(MAP_ASPECT_RATIO)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(Res.drawable.fake_location_map),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                modifier = Modifier.size(Dimens.Media.playIconSize),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Column {
            Text(
                text = stringResource(Res.string.feature_chats_location),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${location.latitude}, ${location.longitude}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UnavailablePart(text: StringResource) {
    Text(
        text = stringResource(text),
        modifier = Modifier.padding(vertical = MaterialTheme.spacing.base),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun LoadingPart() {
    Box(modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.large), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            modifier = Modifier.size(Dimens.MessageAttachment.loadingIndicatorSize),
            strokeWidth = Dimens.Base.progressIndicatorStrokeWidth
        )
    }
}

private fun SharedContact.initial(): String =
    displayName?.trim()?.firstOrNull()?.uppercase()
        ?: phoneNumber.trim().firstOrNull()?.uppercase()
        ?: "?"

@Preview
@Composable
private fun PinnedMediaGridPreview() {
    SparrowTheme {
        PinnedMediaGrid(
            media =
                listOf(
                    ImageUi(id = "preview-1", mimeType = "image/jpeg", byteSize = 0),
                    VideoUi(id = "preview-2", mimeType = "video/mp4", byteSize = 0),
                    ImageUi(id = "preview-3", mimeType = "image/jpeg", byteSize = 0),
                    ImageUi(id = "preview-4", mimeType = "image/jpeg", byteSize = 0),
                    ImageUi(id = "preview-5", mimeType = "image/jpeg", byteSize = 0)
                ),
            onMediaClick = {}
        )
    }
}

private const val MEDIA_COLUMNS = 2
private const val MAX_MEDIA_TILES = 4
private const val MEDIA_TILE_ASPECT_RATIO = 1.15f
private const val MAP_ASPECT_RATIO = 1.8f
private const val MORE_SCRIM_ALPHA = 0.5f
