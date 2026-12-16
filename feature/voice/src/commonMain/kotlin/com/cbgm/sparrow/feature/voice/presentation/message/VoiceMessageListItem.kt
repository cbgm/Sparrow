package com.cbgm.sparrow.feature.voice.presentation.message

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.core.base.messagepart.ui.model.VoiceUi
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.voice.presentation.component.formatVoiceDuration
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * A voice message as a compact list row: play button, [title] and the duration (the playback position
 * while it plays). Used by lists outside the chat, such as the saved voice messages.
 */
@Composable
fun VoiceMessageListItem(
    part: VoiceUi,
    title: String,
    modifier: Modifier = Modifier
) {
    val viewModel =
        koinViewModel<VoiceMessageViewModel>(key = part.instanceKey) {
            parametersOf(part)
        }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    VoiceMessageListItemBody(
        title = title,
        durationMilliseconds = part.durationMilliseconds,
        playbackPositionMilliseconds = uiState.playbackPositionMilliseconds,
        isPlaying = uiState.isPlaying,
        isDownloading = part.localFilePath == null,
        onPlayPauseClick = { part.localFilePath?.let(viewModel::togglePlayback) },
        modifier = modifier
    )
}

@Composable
private fun VoiceMessageListItemBody(
    title: String,
    durationMilliseconds: Long,
    playbackPositionMilliseconds: Long,
    isPlaying: Boolean,
    isDownloading: Boolean,
    onPlayPauseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.base)
    ) {
        FilledIconButton(
            onClick = onPlayPauseClick,
            enabled = !isDownloading,
            modifier = Modifier.size(Dimens.VoiceList.playButtonSize),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        ) {
            if (isDownloading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Dimens.MessageBubble.progressSize),
                    strokeWidth = Dimens.MessageBubble.progressStrokeWidth
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = formatVoiceDuration(
                if (playbackPositionMilliseconds > 0L) playbackPositionMilliseconds else durationMilliseconds
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Preview
@Composable
private fun VoiceMessageListItemPreview() {
    SparrowTheme {
        VoiceMessageListItemBody(
            title = "08.12.26 · 23:58",
            durationMilliseconds = 6_000L,
            playbackPositionMilliseconds = 0L,
            isPlaying = false,
            isDownloading = false,
            onPlayPauseClick = {}
        )
    }
}
