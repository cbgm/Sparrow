package com.cbgm.sparrow.feature.chats.presentation.common.history

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.rememberDelayedVisibility
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import com.cbgm.sparrow.feature.chats.presentation.common.history.component.HistoryEmptyContent
import com.cbgm.sparrow.feature.chats.presentation.common.history.component.HistoryLoadingContent
import com.cbgm.sparrow.feature.chats.presentation.common.history.component.HistorySenderAvatar
import com.cbgm.sparrow.feature.chats.presentation.common.history.component.MessageList
import com.cbgm.sparrow.feature.chats.presentation.common.history.component.rememberDissolvingMessageListState
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.HistoryUi
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageContextAnchor
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageHistoryUiState
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageReactionBurst
import com.cbgm.sparrow.feature.safety.presentation.details.model.MessageSafetyWarningUi

@Composable
internal fun HistoryContent(
    model: HistoryUi,
    listState: LazyListState,
    innerPadding: PaddingValues,
    targetMessageId: String?,
    selectedContextMessageId: String?,
    historyState: MessageHistoryUiState,
    onLoadOlderMessages: () -> Unit,
    onMessageHistoryTargetRequested: (String) -> Unit,
    onContextMessageRequested: (MessageContextAnchor) -> Unit,
    onReactionBurstRequested: (MessageReactionBurst) -> Unit,
    onRetryMessage: (String) -> Unit,
    onSafetyWarningClick: (String, String?, MessageSafetyWarningUi) -> Unit,
    onAttachmentClick: (String, String) -> Unit,
    onContactClick: (SharedContact) -> Unit,
    onPollVoteSubmit: (String, String, Set<String>) -> Unit = { _, _, _ -> },
    onPollClose: (String, String) -> Unit = { _, _ -> },
    onUpdatePhoneBook: ((String) -> Unit)? = null
) {
    val fillModifier = Modifier.fillMaxSize().padding(innerPadding)
    val dissolvingListState =
        rememberDissolvingMessageListState(
            messages = model.messages,
            idOf = { it.id },
            shouldDissolve = { !it.isMine }
        )

    // Do not briefly show a spinner or "no messages" before the first DB emission arrives.
    // Visible messages are always rendered immediately; only placeholders are delayed.
    val showLoading = rememberDelayedVisibility(model.isLoading)
    val showEmpty = rememberDelayedVisibility(
        !model.isLoading && dissolvingListState.messages.isEmpty()
    )

    when {
        model.isLoading -> DelayedHistoryLoadingContent(isVisible = showLoading, modifier = fillModifier)

        dissolvingListState.messages.isEmpty() ->
            DelayedHistoryEmptyContent(
                isVisible = showEmpty,
                title = model.emptyTitle,
                description = model.emptyDescription,
                modifier = fillModifier
            )

        else -> MessageList(
            dissolvingListState = dissolvingListState,
            listState = listState,
            targetMessageId = targetMessageId,
            selectedContextMessageId = selectedContextMessageId,
            onContextMessageRequested = onContextMessageRequested,
            onReactionBurstRequested = onReactionBurstRequested,
            onRetryMessage = onRetryMessage,
            onSafetyWarningClick = onSafetyWarningClick,
            onAttachmentClick = onAttachmentClick,
            onContactClick = onContactClick,
            onPollVoteSubmit = onPollVoteSubmit,
            onPollClose = onPollClose,
            contentPadding = innerPadding,
            historyState = historyState,
            onLoadOlderMessages = onLoadOlderMessages,
            onMessageHistoryTargetRequested = onMessageHistoryTargetRequested,
            onUpdatePhoneBook = onUpdatePhoneBook,
            itemLeadingContent =
                if (model.showSenderAvatars) {
                    { message -> HistorySenderAvatar(message) }
                } else {
                    null
                }
        )
    }
}

@Composable
private fun DelayedHistoryLoadingContent(
    isVisible: Boolean,
    modifier: Modifier = Modifier
) {
    if (isVisible) HistoryLoadingContent(modifier = modifier)
}

@Composable
private fun DelayedHistoryEmptyContent(
    isVisible: Boolean,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    if (isVisible) HistoryEmptyContent(title = title, description = description, modifier = modifier)
}

@Preview
@Composable
private fun HistoryContentPreview() {
    SparrowTheme {
        HistoryContent(
            model = HistoryUi(
                messages = emptyList(),
                isLoading = false,
                emptyTitle = "dfsf",
                emptyDescription = "ddfsd  ff sf",
                showSenderAvatars = false
            ),
            listState = rememberLazyListState(),
            innerPadding = PaddingValues(),
            targetMessageId = null,
            selectedContextMessageId = null,
            historyState = MessageHistoryUiState(
                isLoadingOlder = false,
                hasMore = false,
                loadedThroughMessageId = null
            ),
            onLoadOlderMessages = {},
            onMessageHistoryTargetRequested = {},
            onContextMessageRequested = {},
            onReactionBurstRequested = {},
            onRetryMessage = {},
            onSafetyWarningClick = { _, _, _ -> },
            onAttachmentClick = { _, _ -> },
            onContactClick = {}
        )
    }
}
