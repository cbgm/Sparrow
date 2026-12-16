package com.cbgm.sparrow.feature.chats.presentation.common.history.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.base.messagepart.ui.model.ImageUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.ImageVideoUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.VideoUi
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.FunctionalColors
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.attachments.presentation.component.rememberLocalFileUiState
import com.cbgm.sparrow.feature.attachments.presentation.mapper.toMediaItemUi
import com.cbgm.sparrow.feature.attachments.presentation.model.AttachmentUiState
import com.cbgm.sparrow.feature.media.presentation.component.MediaThumbnail

/**
 * The pictures and videos of a message, filling the bubble's full width to its edges without gaps; the bubble's shape
 * rounds the outer corners.
 */
@Composable
internal fun PhotoVideoMessageBubbleBody(
    imageVideoParts: List<ImageVideoUi>,
    onAttachmentClick: (String) -> Unit
) {
    Content(
        imageVideoParts = imageVideoParts,
        onAttachmentClick = onAttachmentClick
    )
}

@Composable
private fun Content(
    imageVideoParts: List<ImageVideoUi>,
    onAttachmentClick: (String) -> Unit
) {
    val visiblePhotoVideoParts = imageVideoParts.take(MAX_PREVIEW_ATTACHMENTS)
    val hiddenCount = (imageVideoParts.size - MAX_PREVIEW_ATTACHMENTS).coerceAtLeast(0)
    val rows = visiblePhotoVideoParts.chunked(ATTACHMENTS_PER_ROW)
    val gridRowHeight = Dimens.MessageAttachment.mediaWidth / ATTACHMENTS_PER_ROW
    val singleMediaHeight = Dimens.MessageAttachment.mediaWidth / SINGLE_MEDIA_ASPECT_RATIO

    Column(modifier = Modifier.fillMaxWidth()) {
        rows.forEachIndexed { rowIndex, rowParts ->
            val tiles = rowParts.size + if (rowIndex == rows.lastIndex && hiddenCount > 0) 1 else 0
            Row(modifier = Modifier.fillMaxWidth()) {
                // The height is fixed, the tiles share the bubble's width: a longer text makes them wider, not taller.
                val tileModifier =
                    when {
                        tiles > 1 -> Modifier.weight(1f).height(gridRowHeight)
                        imageVideoParts.size == 1 -> Modifier.fillMaxWidth().height(singleMediaHeight)
                        else -> Modifier.fillMaxWidth().height(gridRowHeight)
                    }
                rowParts.forEach { part ->
                    MessageMediaPreview(
                        imageVideoPart = part,
                        onAttachmentClick = onAttachmentClick,
                        modifier = tileModifier
                    )
                }
                if (rowIndex == rows.lastIndex && hiddenCount > 0) {
                    MoreAttachment(
                        additionalCount = hiddenCount,
                        onClick = { onAttachmentClick(imageVideoParts[MAX_PREVIEW_ATTACHMENTS].id) },
                        modifier = tileModifier
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageMediaPreview(
    imageVideoPart: ImageVideoUi,
    onAttachmentClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val attachmentState = rememberLocalFileUiState(imageVideoPart)
    val localFilePath =
        (attachmentState as? AttachmentUiState.Ready)?.value

    Surface(
        modifier = modifier.clickable { onAttachmentClick(imageVideoPart.id) },
        color = FunctionalColors.MediaBackground
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (localFilePath != null) {
                MediaThumbnail(
                    media = imageVideoPart.toMediaItemUi(),
                    localFilePath = localFilePath,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }

            if (attachmentState is AttachmentUiState.Idle || attachmentState is AttachmentUiState.Loading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Dimens.MessageAttachment.loadingIndicatorSize),
                        strokeWidth = Dimens.Base.progressIndicatorStrokeWidth
                    )
                }
            }

            if (imageVideoPart is VideoUi) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .size(Dimens.MessageAttachment.mediaPlayIconSize)
                )
            }
        }
    }
}

@Composable
private fun MoreAttachment(
    additionalCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = FunctionalColors.MediaBackground
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(MaterialTheme.spacing.micro)
        ) {
            Text(
                text = "+$additionalCount",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Preview
@Composable
private fun MediaMessageBubbleBodyPreview() {
    SparrowTheme {
        PhotoVideoMessageBubbleBody(
            imageVideoParts =
                listOf(
                    ImageUi(id = "preview-image", mimeType = "image/jpeg", byteSize = 0),
                    VideoUi(id = "preview-video", mimeType = "video/mp4", byteSize = 0),
                    ImageUi(id = "preview-image-2", mimeType = "image/jpeg", byteSize = 0),
                    ImageUi(id = "preview-image-3", mimeType = "image/jpeg", byteSize = 0)
                ),
            onAttachmentClick = {}
        )
    }
}

private const val MAX_PREVIEW_ATTACHMENTS = 3
private const val ATTACHMENTS_PER_ROW = 2
private const val SINGLE_MEDIA_ASPECT_RATIO = 4f / 3f
