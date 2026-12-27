package com.cbgm.sparrow.feature.search.presentation.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.screenHorizontalPadding
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.search.domain.model.MessageSearchConversationType
import com.cbgm.sparrow.feature.search.presentation.overview.model.MessageSearchResultUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_unknown
import com.cbgm.sparrow.resources.feature_notes_title
import org.jetbrains.compose.resources.stringResource

@Composable
fun SearchResultItem(
    result: MessageSearchResultUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(screenHorizontalPadding())
            .padding(vertical = MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = MaterialTheme.spacing.base)
        ) {
            Text(
                text =
                    if (result.conversationType == MessageSearchConversationType.NOTES) {
                        stringResource(Res.string.feature_notes_title)
                    } else {
                        result.conversationName ?: stringResource(Res.string.base_unknown)
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(MaterialTheme.spacing.micro))
            Text(
                text = result.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            text = result.timestamp,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.Top)
        )
    }
}

@Preview
@Composable
private fun SearchResultItemPreview() {
    SparrowTheme {
        Column {
            SearchResultItem(
                result = MessageSearchResultUi(
                    messageId = "message-1",
                    conversationId = "conversation-1",
                    conversationType = MessageSearchConversationType.GROUP,
                    contactId = null,
                    conversationName = "Development",
                    text = "The new server is running on 192.168.178.60.",
                    timestamp = "20.08.26 01:30"
                ),
                onClick = {}
            )
            SearchResultItem(
                result = MessageSearchResultUi(
                    messageId = "message-2",
                    conversationId = "conversation-2",
                    conversationType = MessageSearchConversationType.DIRECT,
                    contactId = "contact-2",
                    conversationName = "Peter",
                    text = "Use the laptop address instead of the old machine.",
                    timestamp = "19.08.26 22:14"
                ),
                onClick = {}
            )
        }
    }
}
