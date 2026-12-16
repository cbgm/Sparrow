package com.cbgm.sparrow.feature.chats.presentation.overview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.cbgm.sparrow.core.ui.component.SparrowBanner
import com.cbgm.sparrow.core.ui.component.SparrowSearchField
import com.cbgm.sparrow.core.ui.component.SparrowSectionLabel
import com.cbgm.sparrow.core.ui.component.SparrowSwipeRevealItem
import com.cbgm.sparrow.core.ui.component.SwipeActionTone
import com.cbgm.sparrow.core.ui.component.SwipeRevealAction
import com.cbgm.sparrow.core.ui.component.screenHorizontalPadding
import com.cbgm.sparrow.core.ui.component.screenListPadding
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.circle
import com.cbgm.sparrow.core.ui.theme.divider
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.avatar.domain.model.AvatarTarget
import com.cbgm.sparrow.feature.avatar.presentation.component.SparrowAvatar
import com.cbgm.sparrow.feature.chats.presentation.component.RouteWaitingBanner
import com.cbgm.sparrow.feature.chats.presentation.overview.model.ConversationListItemUi
import com.cbgm.sparrow.feature.chats.presentation.overview.model.DraftAttachmentUi
import com.cbgm.sparrow.feature.chats.presentation.overview.model.DraftPreviewUi
import com.cbgm.sparrow.feature.chats.presentation.overview.model.LastMessagePreviewUi
import com.cbgm.sparrow.feature.chats.presentation.overview.model.OverviewUiEvent
import com.cbgm.sparrow.feature.chats.presentation.overview.model.OverviewUiState
import com.cbgm.sparrow.feature.search.presentation.component.SearchResultItem
import com.cbgm.sparrow.feature.search.presentation.overview.model.MessageSearchResultUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_unknown_contact
import com.cbgm.sparrow.resources.feature_attachments_media
import com.cbgm.sparrow.resources.feature_auto_reply
import com.cbgm.sparrow.resources.feature_chats_attachment
import com.cbgm.sparrow.resources.feature_chats_contact_card
import com.cbgm.sparrow.resources.feature_chats_draft_attachments
import com.cbgm.sparrow.resources.feature_chats_draft_file
import com.cbgm.sparrow.resources.feature_chats_draft_label
import com.cbgm.sparrow.resources.feature_chats_draft_picture
import com.cbgm.sparrow.resources.feature_chats_draft_poll
import com.cbgm.sparrow.resources.feature_chats_draft_poll_empty
import com.cbgm.sparrow.resources.feature_chats_draft_video
import com.cbgm.sparrow.resources.feature_chats_forward_search_placeholder
import com.cbgm.sparrow.resources.feature_chats_location
import com.cbgm.sparrow.resources.feature_chats_no_conversations_hint
import com.cbgm.sparrow.resources.feature_chats_no_conversations_yet
import com.cbgm.sparrow.resources.feature_chats_no_messages_yet
import com.cbgm.sparrow.resources.feature_chats_search_result_chats_heading
import com.cbgm.sparrow.resources.feature_chats_search_result_messages_heading
import com.cbgm.sparrow.resources.feature_chats_voice_message
import com.cbgm.sparrow.resources.feature_polls_label
import com.cbgm.sparrow.resources.feature_search_no_results
import org.jetbrains.compose.resources.stringResource

@Composable
fun OverviewScreen(
    uiState: OverviewUiState,
    onUiEvent: (OverviewUiEvent) -> Unit,
    listState: LazyListState,
    innerPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    Content(
        uiState = uiState,
        onUiEvent = onUiEvent,
        listState = listState,
        innerPadding = innerPadding,
        modifier = modifier
    )
}

@Composable
private fun Content(
    uiState: OverviewUiState,
    onUiEvent: (OverviewUiEvent) -> Unit,
    listState: LazyListState,
    innerPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    when {
        // The chats load from the local database in a moment: nothing shows until they are there, never a spinner.
        uiState.isLoading -> Box(modifier = modifier.fillMaxSize().padding(innerPadding))

        uiState.conversations.isEmpty() && uiState.searchQuery.isBlank() ->
            Box(modifier = modifier.fillMaxSize().padding(innerPadding)) {
                EmptyContent(modifier = Modifier.fillMaxSize())
                Column(
                    modifier = Modifier.align(Alignment.TopCenter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (uiState.waitingForRoute) {
                        RouteWaitingBanner(modifier = Modifier.padding(horizontal = MaterialTheme.spacing.micro))
                    }
                    uiState.activeAutoReplyName?.let { name ->
                        ActiveAutoReplyBanner(
                            name = name,
                            onClick = { onUiEvent(OverviewUiEvent.AutoReplyClicked) },
                            modifier =
                                Modifier.padding(
                                    horizontal = MaterialTheme.spacing.screenPadding,
                                    vertical = MaterialTheme.spacing.micro
                                )
                        )
                    }
                }
            }

        else ->
            Box(modifier = modifier.fillMaxSize()) {
                val isSearching = uiState.searchQuery.isNotBlank()
                val hasChats = uiState.conversations.isNotEmpty()
                val hasMessages = uiState.messageSearchResults.isNotEmpty()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = screenListPadding(innerPadding),
                    state = listState
                ) {
                    if (uiState.waitingForRoute) {
                        item(key = "route-waiting") {
                            RouteWaitingBanner(modifier = Modifier.padding(horizontal = MaterialTheme.spacing.micro))
                        }
                    }

                    uiState.activeAutoReplyName?.let { name ->
                        item(key = "active-auto-reply") {
                            ActiveAutoReplyBanner(
                                name = name,
                                onClick = { onUiEvent(OverviewUiEvent.AutoReplyClicked) },
                                modifier = Modifier.padding(
                                    horizontal = MaterialTheme.spacing.screenPadding,
                                    vertical = MaterialTheme.spacing.micro
                                )
                            )
                        }
                    }

                    item(key = "search-field") {
                        SparrowSearchField(
                            searchQuery = uiState.searchQuery,
                            onSearchQueryChanged = { query ->
                                onUiEvent(
                                    OverviewUiEvent.SearchQueryChanged(
                                        query
                                    )
                                )
                            },
                            onClear = { onUiEvent(OverviewUiEvent.SearchQueryChanged("")) },
                            placeholder = stringResource(Res.string.feature_chats_forward_search_placeholder),
                            modifier = Modifier.padding(
                                horizontal = MaterialTheme.spacing.screenPadding,
                                vertical = MaterialTheme.spacing.small
                            )
                        )
                    }

                    when {
                        isSearching && !hasChats && !hasMessages && !uiState.isSearchingMessages -> {
                            emptyResultsItem()
                        }

                        else -> {
                            conversationSection(
                                conversations = uiState.conversations,
                                showHeader = isSearching && hasChats,
                                onChatClick = { onUiEvent(OverviewUiEvent.ChatClicked(it)) },
                                onDeleteChat = { onUiEvent(OverviewUiEvent.DeleteConversation(it)) }
                            )

                            messageSearchSection(
                                messageSearchResults = uiState.messageSearchResults,
                                showSection = isSearching && (hasMessages || uiState.isSearchingMessages),
                                hasChatsAbove = hasChats,
                                onResultClick = { onUiEvent(OverviewUiEvent.MessageResultClicked(it)) }
                            )
                        }
                    }
                }
            }
    }
}

private fun LazyListScope.messageSearchSection(
    messageSearchResults: List<MessageSearchResultUi>,
    showSection: Boolean,
    hasChatsAbove: Boolean,
    onResultClick: (MessageSearchResultUi) -> Unit
) {
    if (!showSection) return

    item(key = "header-messages") {
        SectionHeader(
            title = stringResource(Res.string.feature_chats_search_result_messages_heading),
            topPadding = if (hasChatsAbove) MaterialTheme.spacing.medium else MaterialTheme.spacing.small
        )
    }

    itemsIndexed(
        items = messageSearchResults,
        key = { _, searchResult -> searchResult.messageId }
    ) { index, searchResult ->

        Column {
            SearchResultItem(
                result = searchResult,
                onClick = { onResultClick(searchResult) }
            )

            if (index < messageSearchResults.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(screenHorizontalPadding()),
                    thickness = Dimens.Base.dividerThickness,
                    color = MaterialTheme.colorScheme.divider
                )
            }
        }
    }
}

private fun LazyListScope.emptyResultsItem() {
    item(key = "search-empty") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.spacing.large),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(Res.string.feature_search_no_results),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun LazyListScope.conversationSection(
    conversations: List<ConversationListItemUi>,
    showHeader: Boolean,
    onChatClick: (ConversationListItemUi) -> Unit,
    onDeleteChat: (String) -> Unit
) {
    if (showHeader) {
        item(key = "header-chats") {
            SectionHeader(title = stringResource(Res.string.feature_chats_search_result_chats_heading))
        }
    }

    itemsIndexed(
        items = conversations,
        key = { _, conversation -> "chat_${conversation.conversationId}" }
    ) { index, conversation ->
        SparrowSwipeRevealItem(
            modifier = Modifier.fillMaxWidth(),
            actions = listOf(
                SwipeRevealAction(
                    tone = SwipeActionTone.DESTRUCTIVE,
                    onClick = { onDeleteChat(conversation.conversationId) }
                ) {
                    Icon(
                        imageVector = SparrowIcons.Delete,
                        contentDescription = null
                    )
                }
            )
        ) {
            ConversationItem(
                conversation = conversation,
                onClick = { onChatClick(conversation) }
            )
        }

        if (index < conversations.lastIndex) {
            OverviewDivider()
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    topPadding: Dp = MaterialTheme.spacing.small
) {
    SparrowSectionLabel(
        text = title,
        modifier = Modifier.padding(
            start = MaterialTheme.spacing.screenPadding,
            end = MaterialTheme.spacing.screenPadding,
            top = topPadding,
            bottom = MaterialTheme.spacing.small
        ),
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun OverviewDivider() {
    HorizontalDivider(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = MaterialTheme.spacing.listDividerStart),
        thickness = Dimens.Base.dividerThickness,
        color = MaterialTheme.colorScheme.divider
    )
}

@Composable
private fun ActiveAutoReplyBanner(
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SparrowBanner(
        icon = Icons.AutoMirrored.Filled.Reply,
        accent = MaterialTheme.colorScheme.primary,
        title = stringResource(Res.string.feature_auto_reply),
        description = name,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun lastMessagePreviewText(conversation: ConversationListItemUi): String =
    when {
        conversation.lastMessagePreview == LastMessagePreviewUi.POLL ->
            stringResource(Res.string.feature_polls_label)

        conversation.lastMessage.isNotBlank() -> conversation.lastMessage
        conversation.lastMessagePreview == LastMessagePreviewUi.MEDIA ->
            stringResource(Res.string.feature_attachments_media)

        conversation.lastMessagePreview == LastMessagePreviewUi.LOCATION ->
            stringResource(Res.string.feature_chats_location)

        conversation.lastMessagePreview == LastMessagePreviewUi.CONTACT_CARD ->
            stringResource(Res.string.feature_chats_contact_card)

        conversation.lastMessagePreview == LastMessagePreviewUi.VOICE ->
            stringResource(Res.string.feature_chats_voice_message)

        conversation.hasMessages -> stringResource(Res.string.feature_chats_attachment)
        else -> stringResource(Res.string.feature_chats_no_messages_yet)
    }

/** What is attached ("File", "3 attachments") and the text. */
@Composable
private fun draftContent(draft: DraftPreviewUi): String {
    val attachment =
        when {
            draft.attachmentCount > 1 -> stringResource(
                Res.string.feature_chats_draft_attachments,
                draft.attachmentCount
            )

            draft.attachmentCount == 1 ->
                when (draft.firstAttachment) {
                    DraftAttachmentUi.PICTURE -> stringResource(Res.string.feature_chats_draft_picture)
                    DraftAttachmentUi.VIDEO -> stringResource(Res.string.feature_chats_draft_video)
                    DraftAttachmentUi.FILE, null -> stringResource(Res.string.feature_chats_draft_file)
                }

            else -> null
        }
    return listOfNotNull(
        attachment,
        draft.text.trim().takeIf(String::isNotEmpty)
    ).joinToString(" · ")
}

/** A poll being created: "Poll · question", or that no question is typed yet. */
@Composable
private fun pollDraftContent(question: String): String =
    question.trim().takeIf(String::isNotEmpty)
        ?.let { stringResource(Res.string.feature_chats_draft_poll, it) }
        ?: stringResource(Res.string.feature_chats_draft_poll_empty)

/** "Draft:" in the primary color, then [content]. */
@Composable
private fun draftPreviewText(content: String): AnnotatedString {
    val label = stringResource(Res.string.feature_chats_draft_label)
    val accent = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) { append(label) }
        append(" ")
        append(content)
    }
}

@Composable
private fun ConversationItem(
    conversation: ConversationListItemUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasUnread = conversation.unreadCount > 0

    val unknownContactName = stringResource(Res.string.base_unknown_contact)
    val contactName =
        conversation.contactName.takeIf { name -> conversation.isGroup || name.isNotBlank() }
            ?: unknownContactName
    Column(modifier = modifier.fillMaxWidth()) {
        ListItem(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick),
            leadingContent = {
                SparrowAvatar(
                    name = contactName,
                    target = conversation.avatarTarget,
                    ring = conversation.avatarRing
                )
            },
            headlineContent = {
                Text(
                    text = contactName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            },
            supportingContent = {
                val color =
                    if (hasUnread) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                val draft = conversation.draft
                val pollDraftQuestion = conversation.pollDraftQuestion
                Text(
                    text =
                        when {
                            draft != null -> draftPreviewText(draftContent(draft))
                            pollDraftQuestion != null -> draftPreviewText(
                                pollDraftContent(
                                    pollDraftQuestion
                                )
                            )

                            else -> AnnotatedString(lastMessagePreviewText(conversation))
                        },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = color
                )
            },
            trailingContent = {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.micro)
                ) {
                    Text(
                        text = conversation.timestamp,
                        style = MaterialTheme.typography.labelSmall,
                        color =
                            if (hasUnread) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                    )

                    if (hasUnread) {
                        Box(
                            modifier =
                                Modifier
                                    .sizeIn(
                                        minWidth = Dimens.OverviewScreen.unreadBadgeMinSize,
                                        minHeight = Dimens.OverviewScreen.unreadBadgeMinSize
                                    )
                                    .background(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.shapes.circle
                                    ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (conversation.unreadCount > 99) "99+" else conversation.unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(
                                    horizontal = MaterialTheme.spacing.overviewScreen.unreadBadgeHorizontalPadding,
                                    vertical = MaterialTheme.spacing.overviewScreen.unreadBadgeVerticalPadding
                                )
                            )
                        }
                    }
                }
            },
            colors =
                ListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.background
                )
        )
    }
}

@Composable
private fun EmptyContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = MaterialTheme.spacing.screenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        EmptyCircuitGraphic()

        Text(
            text = stringResource(Res.string.feature_chats_no_conversations_yet),
            modifier = Modifier.padding(top = MaterialTheme.spacing.large),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        Text(
            text = stringResource(Res.string.feature_chats_no_conversations_hint),
            modifier = Modifier.padding(MaterialTheme.spacing.micro),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** You, a dotted path and a contact that is not there yet. */
@Composable
private fun EmptyCircuitGraphic() {
    val you = MaterialTheme.colorScheme.onBackground
    val path = MaterialTheme.colorScheme.outline
    Canvas(
        modifier = Modifier.size(
            width = Dimens.OverviewScreen.emptyGraphicWidth,
            height = Dimens.OverviewScreen.emptyGraphicHeight
        )
    ) {
        val centerY = size.height / 2f
        val dotRadius = Dimens.OverviewScreen.emptyGraphicDotRadius.toPx()
        val contactRadius = Dimens.OverviewScreen.emptyGraphicContactRadius.toPx()
        val stroke = Dimens.OverviewScreen.emptyGraphicStroke.toPx()
        val dash = PathEffect.dashPathEffect(floatArrayOf(stroke, stroke * 4f))
        drawCircle(color = you, radius = dotRadius, center = Offset(dotRadius, centerY))
        drawLine(
            color = path,
            start = Offset(dotRadius * 3f, centerY),
            end = Offset(size.width - contactRadius * 2f, centerY),
            strokeWidth = stroke,
            pathEffect = dash
        )
        drawCircle(
            color = path,
            radius = contactRadius,
            center = Offset(size.width - contactRadius - stroke, centerY),
            style = Stroke(
                width = stroke,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(stroke * 2f, stroke * 2f))
            )
        )
    }
}

@Preview
@Composable
private fun OverviewScreenPreview() {
    SparrowTheme {
        OverviewScreen(
            uiState =
                OverviewUiState(
                    conversations =
                        listOf(
                            ConversationListItemUi(
                                contactId = "1",
                                contactName = "Alice",
                                avatarTarget = AvatarTarget.User("1"),
                                lastMessage = "Hello!",
                                timestamp = "10:00 AM",
                                unreadCount = 3,
                                conversationId = "5"
                            ),
                            ConversationListItemUi(
                                contactId = "2",
                                contactName = "Bob",
                                avatarTarget = AvatarTarget.User("2"),
                                lastMessage = "Sounds good, see you then.",
                                timestamp = "Yesterday",
                                conversationId = "6"
                            )
                        ),
                    activeAutoReplyName = "Vacation"
                ),
            onUiEvent = {},
            listState = LazyListState(),
            innerPadding = PaddingValues()
        )
    }
}
