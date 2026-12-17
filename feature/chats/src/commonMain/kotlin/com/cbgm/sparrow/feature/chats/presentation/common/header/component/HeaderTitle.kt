package com.cbgm.sparrow.feature.chats.presentation.common.header.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.avatar.domain.model.AvatarTarget
import com.cbgm.sparrow.feature.avatar.presentation.component.SparrowAvatar
import com.cbgm.sparrow.feature.chats.presentation.common.header.model.HeaderAvatarKind
import com.cbgm.sparrow.feature.chats.presentation.common.header.model.HeaderUi

@Composable
internal fun HeaderTitle(model: HeaderUi, onClick: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = MaterialTheme.spacing.micro),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val avatarTarget = model.avatarId.takeIf(String::isNotBlank)?.let { id ->
            when (model.avatarKind) {
                HeaderAvatarKind.USER -> AvatarTarget.User(id)
                HeaderAvatarKind.GROUP -> AvatarTarget.Group(id)
                HeaderAvatarKind.NOTES -> null
            }
        }
        val avatarSize = when (model.avatarKind) {
            HeaderAvatarKind.USER, HeaderAvatarKind.NOTES -> Dimens.DirectConversationScreen.topBarAvatarSize
            HeaderAvatarKind.GROUP -> Dimens.GroupConversationScreen.topBarAvatarSize
        }
        SparrowAvatar(
            name = model.title,
            target = avatarTarget,
            size = avatarSize,
            ring = model.ring,
            fallbackPainter = if (model.avatarKind == HeaderAvatarKind.NOTES) rememberVectorPainter(SparrowIcons.Bookmark) else null
        )
        Spacer(modifier = Modifier.width(MaterialTheme.spacing.small))
        if (model.subtitle != null) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = model.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Light,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = model.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Text(
                text = model.title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Light,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
