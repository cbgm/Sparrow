package com.cbgm.sparrow.feature.chats.presentation.notes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.cbgm.sparrow.core.ui.component.FeedbackOverlay
import com.cbgm.sparrow.core.ui.component.FeedbackOverlayData
import com.cbgm.sparrow.core.ui.component.SparrowLazyScaffold
import com.cbgm.sparrow.core.ui.component.SparrowOverlay
import com.cbgm.sparrow.core.ui.component.SparrowOverlayHost
import com.cbgm.sparrow.core.ui.device.clipboard.rememberClipboardWriter
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import com.cbgm.sparrow.feature.attachments.presentation.component.MessageAttachmentViewer
import com.cbgm.sparrow.feature.chats.presentation.common.composer.ComposerContent
import com.cbgm.sparrow.feature.chats.presentation.common.composer.model.IndicatorUiState
import com.cbgm.sparrow.feature.chats.presentation.common.composer.model.MessageComposerUiState
import com.cbgm.sparrow.feature.chats.presentation.common.header.HeaderContent
import com.cbgm.sparrow.feature.chats.presentation.common.header.model.HeaderAvatarKind
import com.cbgm.sparrow.feature.chats.presentation.common.header.model.HeaderUi
import com.cbgm.sparrow.feature.chats.presentation.common.history.HistoryContent
import com.cbgm.sparrow.feature.chats.presentation.common.history.component.AddSharedContactDialog
import com.cbgm.sparrow.feature.chats.presentation.common.history.component.MessageBubble
import com.cbgm.sparrow.feature.chats.presentation.common.history.component.MessageContextHost
import com.cbgm.sparrow.feature.chats.presentation.common.history.mapper.textOrNull
import com.cbgm.sparrow.feature.chats.presentation.common.history.mapper.toMessageAttachmentsUi
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.HistoryUi
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageBubbleUi
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageContextAnchor
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageContextUiState
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageHistoryUiState
import com.cbgm.sparrow.feature.chats.presentation.component.mapper.toSharedContact
import com.cbgm.sparrow.feature.chats.presentation.notes.model.NotesUiEvent
import com.cbgm.sparrow.feature.chats.presentation.notes.model.NotesUiState
import com.cbgm.sparrow.feature.chats.presentation.notes.model.findMessage
import com.cbgm.sparrow.feature.contacts.presentation.overview.ContactAttachmentSelectionRoute
import com.cbgm.sparrow.feature.conversationorchestration.api.model.NotesConversation
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.common_copied
import com.cbgm.sparrow.resources.feature_notes_hint
import com.cbgm.sparrow.resources.feature_notes_only_on_this_phone
import com.cbgm.sparrow.resources.feature_notes_title
import com.cbgm.sparrow.resources.feature_search_title
import org.jetbrains.compose.resources.stringResource

/**
 * The notes chat: the same history, composer and message menu as a chat, without reactions, delivery, security or
 * typing. The header says the notes stay on this phone.
 */
@Composable
fun NotesScreen(
    uiState: NotesUiState,
    composerState: MessageComposerUiState,
    contextState: MessageContextUiState<MessageBubbleUi>,
    indicatorState: IndicatorUiState,
    historyState: MessageHistoryUiState,
    onUiEvent: (NotesUiEvent) -> Unit,
    onForwardMessageRequested: (String) -> Unit,
    modifier: Modifier = Modifier,
    targetMessageId: String? = null
) {
    var viewerMessageId by rememberSaveable { mutableStateOf<String?>(null) }
    var viewerAttachmentId by rememberSaveable { mutableStateOf<String?>(null) }
    var showContactSelection by rememberSaveable { mutableStateOf(false) }
    var pendingSharedContact by remember { mutableStateOf<SharedContact?>(null) }
    var messageContextAnchor by remember { mutableStateOf<MessageContextAnchor?>(null) }
    var feedbackOverlay by remember { mutableStateOf<FeedbackOverlayData?>(null) }

    val clipboardWriter = rememberClipboardWriter()
    val copiedText = stringResource(Res.string.common_copied)
    val contextMenuColor = MaterialTheme.colorScheme.primaryContainer
    val title = stringResource(Res.string.feature_notes_title)
    val activeContextAnchor = messageContextAnchor?.takeIf { anchor -> anchor.messageId == contextState.message?.id }

    Box(modifier = modifier.fillMaxSize()) {
        MessageContextHost(
            anchor = activeContextAnchor,
            menuColor = contextMenuColor,
            onDismiss = {
                messageContextAnchor = null
                onUiEvent(NotesUiEvent.MessageContextDismissed)
            },
            onReplyClick = { contextState.message?.id?.let { onUiEvent(NotesUiEvent.ReplyToMessage(it)) } },
            onForwardClick = { contextState.message?.id?.let(onForwardMessageRequested) },
            // Nobody else is there to react.
            onReactionClick = null,
            showEdit = contextState.canEdit,
            onEditClick = { contextState.message?.id?.let { onUiEvent(NotesUiEvent.EditMessage(it)) } },
            onCopyClick = {
                contextState.message?.textOrNull()?.takeIf(String::isNotBlank)?.let(clipboardWriter::copyText)
                activeContextAnchor?.let { contextAnchor ->
                    feedbackOverlay = FeedbackOverlayData(anchor = contextAnchor.overlayAnchor, text = copiedText, color = contextMenuColor)
                }
            },
            onDeleteClick = { contextState.message?.id?.let { onUiEvent(NotesUiEvent.DeleteMessage(it)) } },
            modifier = Modifier.fillMaxSize(),
            preview = {
                contextState.message?.let { message ->
                    MessageBubble(
                        message = message,
                        onRetryClick = {},
                        onSafetyDetailsClick = {},
                        onAttachmentClick = {},
                        onContactClick = {},
                        onReplyPreviewClick = {},
                        isSearchHighlighted = false,
                        showMetadata = false
                    )
                }
            }
        ) {
            SparrowLazyScaffold(
                modifier = Modifier.fillMaxSize(),
                barColor = MaterialTheme.colorScheme.background,
                containerColor = MaterialTheme.colorScheme.background,
                topBar = { containerColor ->
                    HeaderContent(
                        model =
                            HeaderUi(
                                title = title,
                                avatarId = NotesConversation.ID,
                                avatarKind = HeaderAvatarKind.NOTES,
                                subtitle = stringResource(Res.string.feature_notes_only_on_this_phone)
                            ),
                        containerColor = containerColor,
                        onBackClick = { onUiEvent(NotesUiEvent.BackClicked) },
                        onHeaderClick = null,
                        actions = {
                            IconButton(onClick = { onUiEvent(NotesUiEvent.SearchClicked) }) {
                                Icon(
                                    imageVector = SparrowIcons.Search,
                                    contentDescription = stringResource(Res.string.feature_search_title),
                                    modifier = Modifier.size(Dimens.TopBar.iconSize)
                                )
                            }
                        }
                    )
                },
                bottomBar = { containerColor ->
                    BottomBar(
                        composerState = composerState,
                        indicatorState = indicatorState,
                        containerColor = containerColor,
                        onUiEvent = onUiEvent,
                        onContactAttachmentClick = { showContactSelection = true }
                    )
                }
            ) { innerPadding, listState ->
                HistoryContent(
                    model =
                        HistoryUi(
                            messages = uiState.messages,
                            isLoading = uiState.isLoading,
                            emptyTitle = title,
                            emptyDescription = stringResource(Res.string.feature_notes_hint)
                        ),
                    listState = listState,
                    innerPadding = innerPadding,
                    targetMessageId = targetMessageId,
                    selectedContextMessageId = messageContextAnchor?.messageId,
                    historyState = historyState,
                    onLoadOlderMessages = { onUiEvent(NotesUiEvent.LoadOlderMessages) },
                    onMessageHistoryTargetRequested = { onUiEvent(NotesUiEvent.MessageHistoryTargetRequested(it)) },
                    onContextMessageRequested = { anchor ->
                        messageContextAnchor = anchor
                        onUiEvent(NotesUiEvent.MessageContextRequested(anchor.messageId))
                    },
                    onReactionBurstRequested = {},
                    onRetryMessage = {},
                    onSafetyWarningClick = { _, _, _ -> },
                    onAttachmentClick = { messageId, attachmentId ->
                        viewerMessageId = messageId
                        viewerAttachmentId = attachmentId
                    },
                    onContactClick = { contact -> pendingSharedContact = contact }
                )
            }
        }

        feedbackOverlay?.let { feedback ->
            SparrowOverlay(anchor = feedback.anchor) {
                FeedbackOverlay(text = feedback.text, color = feedback.color, onDismiss = { feedbackOverlay = null })
            }
        }
    }

    SparrowOverlayHost(
        visible = showContactSelection,
        onDismissRequest = { showContactSelection = false },
        horizontalPadding = MaterialTheme.spacing.zero,
        topPadding = MaterialTheme.spacing.times(6)
    ) { dismissOverlay ->
        ContactAttachmentSelectionRoute(
            onContactSelected = { contact ->
                contact.toSharedContact()?.let { sharedContact ->
                    dismissOverlay()
                    onUiEvent(NotesUiEvent.ShareContact(sharedContact))
                }
            },
            onBack = dismissOverlay,
            modifier = Modifier.fillMaxSize()
        )
    }

    pendingSharedContact?.let { contact ->
        AddSharedContactDialog(
            contact = contact,
            onConfirm = {
                pendingSharedContact = null
                onUiEvent(NotesUiEvent.AddSharedContact(contact))
            },
            onDismiss = { pendingSharedContact = null }
        )
    }

    val currentViewerMessage = uiState.findMessage(viewerMessageId)
    val currentViewerAttachmentId = viewerAttachmentId
    if (currentViewerMessage != null && currentViewerAttachmentId != null) {
        MessageAttachmentViewer(
            attachments = currentViewerMessage.toMessageAttachmentsUi(),
            selectedAttachmentId = currentViewerAttachmentId,
            canSaveToCameraRoll = true,
            onDismiss = {
                viewerMessageId = null
                viewerAttachmentId = null
            },
            onError = { error -> onUiEvent(NotesUiEvent.AttachmentError(error)) }
        )
    }
}

@Composable
private fun BottomBar(
    composerState: MessageComposerUiState,
    indicatorState: IndicatorUiState,
    containerColor: Color,
    onUiEvent: (NotesUiEvent) -> Unit,
    onContactAttachmentClick: () -> Unit
) {
    ComposerContent(
        composerState = composerState,
        indicatorState = indicatorState,
        containerColor = containerColor,
        onMessageTextChanged = { onUiEvent(NotesUiEvent.MessageTextChanged(it)) },
        onSendClick = { onUiEvent(NotesUiEvent.SendClicked) },
        onCancelReply = { onUiEvent(NotesUiEvent.CancelReply) },
        onCancelEdit = { onUiEvent(NotesUiEvent.CancelEdit) },
        onMediaSelected = { onUiEvent(NotesUiEvent.MediaSelected(it)) },
        onOpenFilePicker = { onUiEvent(NotesUiEvent.OpenFilePicker(it)) },
        onContactAttachmentClick = onContactAttachmentClick,
        onLocationCaptureStarted = { onUiEvent(NotesUiEvent.LocationCaptureStarted) },
        onLocationCaptured = { onUiEvent(NotesUiEvent.ShareCurrentLocation(it)) },
        onLocationCaptureFailed = { onUiEvent(NotesUiEvent.LocationCaptureFailed(it)) },
        onAttachmentError = { onUiEvent(NotesUiEvent.AttachmentError(it)) },
        onVoiceSendClick = { onUiEvent(NotesUiEvent.VoiceSendClicked) }
    )
}
