package com.cbgm.sparrow.feature.chats.presentation.common.history.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.base.message.domain.model.MessageContentStatus
import com.cbgm.sparrow.core.base.message.domain.model.MessageDeliveryStatus
import com.cbgm.sparrow.core.base.messagepart.ui.model.TextUi
import com.cbgm.sparrow.core.ui.component.SparrowDayRail
import com.cbgm.sparrow.core.ui.component.SparrowDaySeparator
import com.cbgm.sparrow.core.ui.component.rememberDayRailState
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.core.util.logging.ChatOpenTrace
import com.cbgm.sparrow.core.util.time.MILLISECONDS_PER_DAY
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.core.util.time.formatMessageTime
import com.cbgm.sparrow.core.util.time.localEpochDay
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import com.cbgm.sparrow.feature.chats.domain.model.MessageSecurity
import com.cbgm.sparrow.feature.chats.domain.model.group.ChatMessageType
import com.cbgm.sparrow.feature.chats.presentation.common.history.mapper.expenseActivityPartOrNull
import com.cbgm.sparrow.feature.chats.presentation.common.history.mapper.toDayRailDay
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageBubbleUi
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageContextAnchor
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageDayUi
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageHistoryUiState
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageReactionBurst
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageReactionUi
import com.cbgm.sparrow.feature.expenses.presentation.message.ExpenseActivityMessage
import com.cbgm.sparrow.feature.safety.presentation.details.model.MessageSafetyWarningUi
import kotlinx.coroutines.flow.first

private const val LOAD_MORE_THRESHOLD = 8

@Composable
internal fun MessageList(
    dissolvingListState: DissolvingMessageListState<MessageBubbleUi>,
    listState: LazyListState,
    targetMessageId: String?,
    selectedContextMessageId: String?,
    onContextMessageRequested: (MessageContextAnchor) -> Unit,
    onReactionBurstRequested: (MessageReactionBurst) -> Unit,
    onRetryMessage: (String) -> Unit,
    onSafetyWarningClick: (String, String?, MessageSafetyWarningUi) -> Unit,
    onAttachmentClick: (String, String) -> Unit,
    onContactClick: (SharedContact) -> Unit,
    onPollVoteSubmit: (String, String, Set<String>) -> Unit = { _, _, _ -> },
    onPollClose: (String, String) -> Unit = { _, _ -> },
    contentPadding: PaddingValues,
    historyState: MessageHistoryUiState,
    onLoadOlderMessages: () -> Unit,
    onMessageHistoryTargetRequested: (String) -> Unit,
    itemLeadingContent: (@Composable (MessageBubbleUi) -> Unit)? = null,
    onUpdatePhoneBook: ((String) -> Unit)? = null
) {
    val messages = dissolvingListState.messages

    LaunchedEffect(listState) {
        ChatOpenTrace.event("message list entered composition")
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.any { it.key != "history-loading" } }
            .first { visible -> visible }
        ChatOpenTrace.end("first message item laid out (not necessarily drawn yet)")
    }

    val messageIds = remember(messages) { messages.map(MessageBubbleUi::id) }

    val searchTargetState =
        rememberMessageSearchTargetState(
            targetMessageId = targetMessageId,
            messageIds = messageIds,
            listState = listState
        )
    val replyJumpState =
        rememberMessageJumpState(
            messageIds = messageIds,
            listState = listState,
            onTargetMissing = onMessageHistoryTargetRequested
        )
    val dayJumpState =
        rememberMessageJumpState(
            messageIds = messageIds,
            listState = listState,
            onTargetMissing = onMessageHistoryTargetRequested,
            alignToTop = true
        )
    val dayRailState = rememberDayRailState()
    val railDays = remember(historyState.days) { historyState.days.map(MessageDayUi::toDayRailDay) }
    val today = remember(messages) { localEpochDay(SystemClock.nowEpochMilliseconds()) }
    val firstOfDayIds =
        remember(messages) {
            messages
                .filterIndexed { index, message ->
                    val older = messages.getOrNull(index + 1)
                    older == null || localEpochDay(older.writtenAt) != localEpochDay(message.writtenAt)
                }.mapTo(mutableSetOf(), MessageBubbleUi::id)
        }
    val pickDay: (Long) -> Unit = { epochDay ->
        historyState.days.firstOrNull { it.epochDay == epochDay }?.let { day -> dayJumpState.jumpTo(day.firstMessageId) }
    }
    AutoScrollToNewestOwnMessage(
        messages = messages,
        searchTargetHandled = searchTargetState.isHandled,
        listState = listState
    )

    HandleMessageHistoryPagination(
        listState = listState,
        historyState = historyState,
        messageCount = messages.size,
        onLoadOlderMessages = onLoadOlderMessages
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            reverseLayout = true,
            contentPadding =
                PaddingValues(
                    start = MaterialTheme.spacing.messageList.horizontalPadding,
                    top = contentPadding.calculateTopPadding() + MaterialTheme.spacing.screenPadding,
                    end = MaterialTheme.spacing.messageList.horizontalPadding,
                    bottom = contentPadding.calculateBottomPadding() + MaterialTheme.spacing.screenPadding
                ),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.base)
        ) {
            items(items = messages, key = MessageBubbleUi::id) { message ->
                Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.base)) {
                    if (message.id in firstOfDayIds) {
                        SparrowDaySeparator(
                            writtenAt = message.writtenAt,
                            today = today,
                            railState = dayRailState,
                            onDayPicked = pickDay
                        )
                    }
                    MessageDissolve(
                        messageId = message.id,
                        state = dissolvingListState
                    ) {
                        val expensePart = message.expenseActivityPartOrNull()

                        when {
                            message.type != ChatMessageType.USER -> {
                                MembershipSystemMessage(
                                    type = message.type,
                                    memberName = message.senderName,
                                    phoneNumber = message.parts.filterIsInstance<TextUi>().firstOrNull()?.text,
                                    onUpdatePhoneBook =
                                        onUpdatePhoneBook.takeIf {
                                            message.type == ChatMessageType.CONTACT_PHONE_NUMBER_CHANGED
                                        }
                                )
                            }

                            expensePart != null -> {
                                ExpenseActivityMessage(
                                    part = expensePart,
                                    senderName = message.senderName,
                                    isMine = message.isMine,
                                    isFailed = message.deliveryStatus == MessageDeliveryStatus.FAILED,
                                    onRetry = { onRetryMessage(message.id) }
                                )
                            }

                            else -> {
                                MessageBubble(
                                    message = message,
                                    onRetryClick = { onRetryMessage(message.id) },
                                    onSafetyDetailsClick = { warning ->
                                        onSafetyWarningClick(
                                            message.id,
                                            message.groupExtension?.senderContactId,
                                            warning
                                        )
                                    },
                                    onAttachmentClick = { attachmentId ->
                                        onAttachmentClick(
                                            message.id,
                                            attachmentId
                                        )
                                    },
                                    onContactClick = onContactClick,
                                    onReplyPreviewClick = replyJumpState.jumpTo,
                                    onContextMessageRequested = onContextMessageRequested,
                                    onReactionsClick = { anchor ->
                                        onReactionBurstRequested(
                                            MessageReactionBurst(
                                                reactions = message.reactions,
                                                anchor = anchor
                                            )
                                        )
                                    },
                                    onPollVoteSubmit = onPollVoteSubmit,
                                    onPollClose = onPollClose,
                                    isContextSelected = selectedContextMessageId == message.id,
                                    isSearchHighlighted =
                                        message.id == searchTargetState.highlightedMessageId ||
                                            message.id == replyJumpState.highlightedMessageId ||
                                            message.id == dayJumpState.highlightedMessageId,
                                    leadingContent = {
                                        if (!message.isMine) {
                                            itemLeadingContent?.invoke(message)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
            if (historyState.isLoadingOlder) {
                item(key = "history-loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = MaterialTheme.spacing.micro),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(MaterialTheme.spacing.small)
                                .size(Dimens.MessageList.loadingSize),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = Dimens.MessageList.loadingStroke
                        )
                    }
                }
            }
        }

        ScrollToBottomButton(
            listState = listState,
            reverseLayout = true,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = MaterialTheme.spacing.base,
                    bottom = contentPadding.calculateBottomPadding() + MaterialTheme.spacing.base
                )
        )
        SparrowDayRail(
            state = dayRailState,
            days = railDays,
            today = today,
            contentPadding = contentPadding,
            onDayPicked = pickDay
        )
    }
}

@Composable
private fun HandleMessageHistoryPagination(
    listState: LazyListState,
    historyState: MessageHistoryUiState,
    messageCount: Int,
    onLoadOlderMessages: () -> Unit
) {
    val shouldLoadOlderMessages by remember(
        listState,
        historyState.hasMore,
        historyState.isLoadingOlder,
        messageCount
    ) {
        derivedStateOf {
            if (
                !historyState.hasMore ||
                historyState.isLoadingOlder ||
                messageCount == 0
            ) {
                return@derivedStateOf false
            }

            val lastVisibleIndex =
                listState.layoutInfo.visibleItemsInfo
                    .maxOfOrNull { it.index }
                    ?: return@derivedStateOf false

            lastVisibleIndex >=
                listState.layoutInfo.totalItemsCount - LOAD_MORE_THRESHOLD
        }
    }

    LaunchedEffect(
        shouldLoadOlderMessages,
        historyState.loadedThroughMessageId
    ) {
        if (shouldLoadOlderMessages) {
            onLoadOlderMessages()
        }
    }
}

@Composable
private fun AutoScrollToNewestOwnMessage(
    messages: List<MessageBubbleUi>,
    searchTargetHandled: Boolean,
    listState: LazyListState
) {
    val newestMessage = messages.firstOrNull()
    // Survives leaving the screen (e.g. group expenses), so coming back keeps the scroll position
    // instead of treating the same newest message as new.
    var lastSeenNewestMessageId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(newestMessage?.id) {
        val newestMessageId = newestMessage?.id ?: return@LaunchedEffect
        val previousNewestMessageId = lastSeenNewestMessageId
        if (previousNewestMessageId == newestMessageId) return@LaunchedEffect
        lastSeenNewestMessageId = newestMessageId
        if (
            previousNewestMessageId != null &&
            searchTargetHandled &&
            newestMessage.isMine
        ) {
            listState.animateScrollToItem(index = 0)
        }
    }
}

@Preview(heightDp = 700)
@Composable
private fun MessageListPreview() {
    SparrowTheme {
        val messages =
            remember {
                listOf(
                    MessageBubbleUi(
                        writtenAt = SystemClock.nowEpochMilliseconds(),
                        id = "4",
                        isMine = true,
                        security = MessageSecurity.END_TO_END_ENCRYPTED,
                        contentStatus = MessageContentStatus.READABLE,
                        deliveryStatus = MessageDeliveryStatus.READ,
                        parts = listOf(
                            TextUi(
                                id = "preview-text",
                                text = "Yes, that sounds good 👍",
                                isContentFailed = false
                            )
                        )
                    ),
                    MessageBubbleUi(
                        writtenAt = SystemClock.nowEpochMilliseconds(),
                        id = "3",
                        isMine = false,
                        security = MessageSecurity.END_TO_END_ENCRYPTED,
                        contentStatus = MessageContentStatus.READABLE,
                        deliveryStatus = MessageDeliveryStatus.READ,
                        senderName = "Chris",
                        parts = listOf(
                            TextUi(
                                id = "preview-text",
                                text = "Should we meet around 18:00? Or do we not? Tell me",
                                isContentFailed = false
                            )
                        )
                    ),
                    MessageBubbleUi(
                        writtenAt = SystemClock.nowEpochMilliseconds(),
                        id = "2",
                        isMine = true,
                        security = MessageSecurity.END_TO_END_ENCRYPTED,
                        contentStatus = MessageContentStatus.READABLE,
                        deliveryStatus = MessageDeliveryStatus.DELIVERED,
                        parts = listOf(
                            TextUi(
                                id = "preview-text",
                                text = "I'm free this evening.",
                                isContentFailed = false
                            )
                        )
                    ),
                    MessageBubbleUi(
                        writtenAt = SystemClock.nowEpochMilliseconds(),
                        id = "1",
                        isMine = false,
                        security = MessageSecurity.END_TO_END_ENCRYPTED,
                        contentStatus = MessageContentStatus.READABLE,
                        deliveryStatus = MessageDeliveryStatus.READ,
                        senderName = "Chris",
                        reactions =
                            listOf(
                                MessageReactionUi(
                                    emoji = "❤️",
                                    count = 2,
                                    reactedByMe = false
                                )
                            ),
                        parts = listOf(
                            TextUi(
                                id = "preview-text",
                                text = "Hey! How are you?",
                                isContentFailed = false
                            )
                        )
                    )
                )
            }

        val dissolvingListState =
            rememberDissolvingMessageListState(
                messages = messages,
                idOf = MessageBubbleUi::id,
                shouldDissolve = { false }
            )

        MessageList(
            dissolvingListState = dissolvingListState,
            listState = rememberLazyListState(),
            targetMessageId = null,
            selectedContextMessageId = null,
            onContextMessageRequested = {},
            onReactionBurstRequested = {},
            onRetryMessage = {},
            onSafetyWarningClick = { _, _, _ -> },
            onAttachmentClick = { _, _ -> },
            onContactClick = {},
            contentPadding = PaddingValues(),
            historyState = MessageHistoryUiState(
                isLoadingOlder = true,
                hasMore = true,
                loadedThroughMessageId = "4"
            ),
            onLoadOlderMessages = {},
            onMessageHistoryTargetRequested = {}
        )
    }
}

@Preview(heightDp = 700)
@Composable
private fun MessageListDaysPreview() {
    SparrowTheme {
        val now = remember { SystemClock.nowEpochMilliseconds() }
        val messages = remember { previewMessagesOverDays(now) }
        val days =
            remember {
                messages
                    .groupBy { localEpochDay(it.writtenAt) }
                    .map { (epochDay, dayMessages) ->
                        MessageDayUi(
                            epochDay = epochDay,
                            firstMessageId = dayMessages.last().id,
                            firstMessageAt = dayMessages.last().writtenAt,
                            messageCount = dayMessages.size
                        )
                    }
            }
        val dissolvingListState =
            rememberDissolvingMessageListState(
                messages = messages,
                idOf = MessageBubbleUi::id,
                shouldDissolve = { false }
            )

        MessageList(
            dissolvingListState = dissolvingListState,
            listState = rememberLazyListState(),
            targetMessageId = null,
            selectedContextMessageId = null,
            onContextMessageRequested = {},
            onReactionBurstRequested = {},
            onRetryMessage = {},
            onSafetyWarningClick = { _, _, _ -> },
            onAttachmentClick = { _, _ -> },
            onContactClick = {},
            contentPadding = PaddingValues(),
            historyState = MessageHistoryUiState(hasMore = false, days = days),
            onLoadOlderMessages = {},
            onMessageHistoryTargetRequested = {}
        )
    }
}

/** A few messages on each of [PREVIEW_DAYS_AGO], newest first like the chat delivers them. */
private fun previewMessagesOverDays(now: Long): List<MessageBubbleUi> =
    PREVIEW_DAYS_AGO.flatMapIndexed { dayIndex, daysAgo ->
        val dayStart = now - daysAgo * MILLISECONDS_PER_DAY - (now % MILLISECONDS_PER_DAY)
        List(3 + dayIndex % 3) { messageIndex ->
            val writtenAt = dayStart + (9 + messageIndex * 3) * MILLISECONDS_PER_HOUR
            MessageBubbleUi(
                id = "preview-$dayIndex-$messageIndex",
                isMine = messageIndex % 2 == 1,
                security = MessageSecurity.END_TO_END_ENCRYPTED,
                contentStatus = MessageContentStatus.READABLE,
                deliveryStatus = MessageDeliveryStatus.READ,
                time = formatMessageTime(writtenAt),
                writtenAt = writtenAt,
                parts =
                    listOf(
                        TextUi(
                            id = "preview-text-$dayIndex-$messageIndex",
                            text = PREVIEW_TEXTS[(dayIndex + messageIndex) % PREVIEW_TEXTS.size],
                            isContentFailed = false
                        )
                    )
            )
        }.reversed()
    }

private const val MILLISECONDS_PER_HOUR = 3_600_000L

private val PREVIEW_DAYS_AGO = listOf(0, 1, 2, 4, 7, 12, 20, 33, 47, 61, 90, 400)

private val PREVIEW_TEXTS =
    listOf(
        "Are we still on for Friday?",
        "Sure, 7 pm at the usual place",
        "Running 10 min late",
        "No problem, I'll order",
        "Did you get home ok?",
        "Yes, all fine",
        "Can you send me the photos from last weekend?"
    )
