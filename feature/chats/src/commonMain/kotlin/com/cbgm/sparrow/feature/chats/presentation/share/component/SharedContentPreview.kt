package com.cbgm.sparrow.feature.chats.presentation.share.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.media.presentation.component.MediaSelectionPreview
import com.cbgm.sparrow.feature.media.presentation.model.MediaSelectionUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_chats_share_attachment_count
import com.cbgm.sparrow.resources.feature_chats_share_preparing
import org.jetbrains.compose.resources.pluralStringResource

/** What is being shared, shown above the chat list: the attachments (each removable) and the start of the text. */
@Composable
internal fun SharedContentPreview(
    media: List<MediaSelectionUi>,
    text: String,
    preparingCount: Int,
    onRemoveMedia: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (media.isEmpty() && text.isEmpty() && preparingCount == 0) return
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(
                    start = MaterialTheme.spacing.screenPadding,
                    end = MaterialTheme.spacing.screenPadding,
                    bottom = MaterialTheme.spacing.small
                )
    ) {
        MediaSelectionPreview(
            media = media,
            onClick = {},
            onRemove = onRemoveMedia
        )
        if (preparingCount > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                modifier = Modifier.padding(top = MaterialTheme.spacing.micro)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Dimens.Base.progressButtonIndicatorSize),
                    strokeWidth = Dimens.Base.progressIndicatorStrokeWidth
                )
                Text(
                    text = pluralStringResource(Res.plurals.feature_chats_share_preparing, preparingCount, preparingCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (media.isNotEmpty()) {
            Text(
                text = pluralStringResource(Res.plurals.feature_chats_share_attachment_count, media.size, media.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = MaterialTheme.spacing.micro)
            )
        }
        if (text.isNotEmpty()) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = MaterialTheme.spacing.micro)
            )
        }
    }
}
