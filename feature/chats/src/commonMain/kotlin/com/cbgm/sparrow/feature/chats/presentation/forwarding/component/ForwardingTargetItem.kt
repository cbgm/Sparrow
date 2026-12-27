package com.cbgm.sparrow.feature.chats.presentation.forwarding.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextOverflow
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.Alpha
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.avatar.presentation.component.SparrowAvatar
import com.cbgm.sparrow.feature.chats.presentation.forwarding.model.ForwardingTargetUi

@Composable
internal fun ForwardingTargetItem(
    target: ForwardingTargetUi,
    onClick: () -> Unit,
    showDivider: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ListItem(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .padding(vertical = MaterialTheme.spacing.micro),
            leadingContent = {
                SparrowAvatar(
                    name = target.displayName,
                    target = target.avatarTarget,
                    fallbackPainter = if (target.isNotes) rememberVectorPainter(SparrowIcons.Bookmark) else null
                )
            },
            headlineContent = {
                Text(
                    text = target.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            },
            // The screen's background shows through, as in the other lists; the ripple still covers the whole row.
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )

        // Same divider as the contact list.
        if (showDivider) {
            HorizontalDivider(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = MaterialTheme.spacing.listDividerStart),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = Alpha.itemDivider)
            )
        }
    }
}
