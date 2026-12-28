package com.cbgm.sparrow.feature.chats.presentation.common.header.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.base.message.domain.model.MessageContentStatus
import com.cbgm.sparrow.core.base.message.domain.model.MessageDeliveryStatus
import com.cbgm.sparrow.core.base.messagepart.ui.model.ContactUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.ExpenseBoardUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.FileUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.ImageVideoUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.LocationUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.PollUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.TextUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.VoiceUi
import com.cbgm.sparrow.core.base.messagepart.ui.model.imageVideoParts
import com.cbgm.sparrow.core.ui.helper.darker
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.core.util.time.formatMessageTimestamp
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import com.cbgm.sparrow.feature.chats.domain.model.MessageSecurity
import com.cbgm.sparrow.feature.chats.presentation.common.history.component.VoiceMessageBubbleBody
import com.cbgm.sparrow.feature.chats.presentation.common.history.mapper.textPartOrNull
import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageBubbleUi
import com.cbgm.sparrow.feature.chats.presentation.group.model.GroupPinUi
import com.cbgm.sparrow.feature.expenses.presentation.message.ExpenseBoardMessageContent
import com.cbgm.sparrow.feature.expenses.presentation.pin.ExpensePinContent
import com.cbgm.sparrow.feature.polls.presentation.message.PollMessageContent
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_close
import com.cbgm.sparrow.resources.feature_chats_attachment
import com.cbgm.sparrow.resources.feature_chats_pinned_at
import com.cbgm.sparrow.resources.feature_chats_pinned_by
import com.cbgm.sparrow.resources.feature_chats_pinned_by_you
import com.cbgm.sparrow.resources.feature_chats_pinned_message
import com.cbgm.sparrow.resources.feature_expenses_board
import com.cbgm.sparrow.resources.ic_pin
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun GroupPinnedMessageBar(
    pin: GroupPinUi,
    onClick: () -> Unit,
    onUnpinClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = MaterialTheme.spacing.small,
                vertical = MaterialTheme.spacing.base
            )
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        when (pin) {
            is GroupPinUi.Expenses -> ExpensePinContent(pin = pin.summary)
            is GroupPinUi.Message -> PinnedMessageSummary(
                message = pin.message,
                pinnedAtEpochMilliseconds = pin.pinnedAtEpochMilliseconds,
                canUnpin = pin.canUnpin,
                onUnpinClick = onUnpinClick
            )
        }
    }
}

@Composable
private fun PinnedMessageSummary(
    message: MessageBubbleUi,
    pinnedAtEpochMilliseconds: Long,
    canUnpin: Boolean,
    onUnpinClick: () -> Unit
) {
    val fallback = stringResource(Res.string.feature_chats_attachment)
    val boardLabel = stringResource(Res.string.feature_expenses_board)
    val preview =
        if (message.parts.any { it is ExpenseBoardUi }) {
            boardLabel
        } else {
            message.pinnedPreviewText(
                fallback
            )
        }
    val sender = message.senderName?.takeIf { !message.isMine && it.isNotBlank() }
    val pinnedTime = formatMessageTimestamp(pinnedAtEpochMilliseconds)
    val label = sender?.let { "$it \u00B7 $pinnedTime" } ?: pinnedTime

    Row(
        modifier = Modifier.padding(
            vertical = MaterialTheme.spacing.micro
        ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_pin),
            contentDescription = null,
            modifier = Modifier
                .padding(horizontal = MaterialTheme.spacing.medium)
                .size(Dimens.MessageBubble.iconSize),
            tint = MaterialTheme.colorScheme.primary
        )

        Column(modifier = Modifier.weight(1f).padding(end = MaterialTheme.spacing.small)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (canUnpin) {
            IconButton(onClick = onUnpinClick) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.MessageBubble.iconSize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * The pinned message in a bottom sheet: who pinned it and when, then its parts directly on the sheet, never as a
 * chat bubble ([PinnedMessageParts]). Pictures and videos come first, then files, voice, contact, location and poll,
 * the text last. Content taller than the screen scrolls below the fixed header and fades out at the bottom.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PinnedMessageSheet(
    pin: PinnedMessageSheetUi,
    onDismiss: () -> Unit,
    onAttachmentClick: (String) -> Unit,
    onContactClick: (SharedContact) -> Unit,
    onPollVoteSubmit: (String, String, Set<String>) -> Unit,
    onPollClose: (String, String) -> Unit
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        PinnedMessageSheetHeader(pin = pin, onClose = close)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PinnedMessageSheetBody(
            message = pin.message,
            onAttachmentClick = onAttachmentClick,
            onContactClick = onContactClick,
            onPollVoteSubmit = onPollVoteSubmit,
            onPollClose = onPollClose,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

/** What the pin sheet shows: the message and who pinned it when. */
internal data class PinnedMessageSheetUi(
    val message: MessageBubbleUi,
    val pinnedAtEpochMilliseconds: Long,
    val pinnedByName: String?,
    val isPinnedByMe: Boolean
)

@Composable
private fun PinnedMessageSheetHeader(
    pin: PinnedMessageSheetUi,
    onClose: () -> Unit
) {
    val pinnedAt = formatMessageTimestamp(pin.pinnedAtEpochMilliseconds)
    val pinnedBy =
        when {
            pin.isPinnedByMe -> stringResource(Res.string.feature_chats_pinned_by_you, pinnedAt)
            pin.pinnedByName != null -> stringResource(
                Res.string.feature_chats_pinned_by,
                pin.pinnedByName,
                pinnedAt
            )

            else -> stringResource(Res.string.feature_chats_pinned_at, pinnedAt)
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(
                    start = MaterialTheme.spacing.screenPadding,
                    end = MaterialTheme.spacing.small
                )
                .padding(bottom = MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.feature_chats_pinned_message),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = pinnedBy,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onClose) {
            Icon(
                imageVector = SparrowIcons.Close,
                contentDescription = stringResource(Res.string.base_close),
                modifier = Modifier.size(Dimens.TopBar.iconSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PinnedMessageSheetBody(
    message: MessageBubbleUi,
    onAttachmentClick: (String) -> Unit,
    onContactClick: (SharedContact) -> Unit,
    onPollVoteSubmit: (String, String, Set<String>) -> Unit,
    onPollClose: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    Box(modifier = modifier) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = MaterialTheme.spacing.screenPadding)
                    .padding(
                        top = MaterialTheme.spacing.large,
                        bottom = MaterialTheme.spacing.large
                    ),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large)
        ) {
            PinnedMessageParts(
                message = message,
                onAttachmentClick = onAttachmentClick,
                onContactClick = onContactClick,
                onPollVoteSubmit = onPollVoteSubmit,
                onPollClose = onPollClose
            )
        }
        if (scrollState.canScrollForward) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(Dimens.PinnedMessageSheet.scrollFadeHeight)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MaterialTheme.colorScheme.surface)
                            )
                        )
            )
        }
    }
}

@Composable
private fun PinnedMessageParts(
    message: MessageBubbleUi,
    onAttachmentClick: (String) -> Unit,
    onContactClick: (SharedContact) -> Unit,
    onPollVoteSubmit: (String, String, Set<String>) -> Unit,
    onPollClose: (String, String) -> Unit
) {
    val parts = message.parts
    parts.filterIsInstance<ExpenseBoardUi>().firstOrNull()?.let { board ->
        ExpenseBoardMessageContent(board = board, modifier = Modifier.fillMaxWidth())
    }
    parts.imageVideoParts().takeIf(List<ImageVideoUi>::isNotEmpty)?.let { media ->
        PinnedMediaGrid(media = media, onMediaClick = onAttachmentClick)
    }
    parts.filterIsInstance<FileUi>().takeIf(List<FileUi>::isNotEmpty)?.let { files ->
        PinnedFiles(files = files)
    }
    parts.filterIsInstance<VoiceUi>().forEach { voice ->
        VoiceMessageBubbleBody(
            part = voice,
            modifier = Modifier.fillMaxWidth(),
            buttonColor = MaterialTheme.colorScheme.background.darker(0.98f)
        )
    }
    parts.filterIsInstance<ContactUi>().forEach { contact ->
        PinnedContact(contact = contact, onContactClick = onContactClick)
    }
    parts.filterIsInstance<LocationUi>().forEach { location ->
        PinnedLocation(location = location, onClick = { onAttachmentClick(location.id) })
    }
    parts.filterIsInstance<PollUi>().forEach { poll ->
        PollMessageContent(
            part = poll,
            onVoteSubmit = { selectedOptionIds ->
                onPollVoteSubmit(
                    message.id,
                    poll.id,
                    selectedOptionIds
                )
            },
            onClosePoll = { onPollClose(message.id, poll.id) },
            onMediaClick = { index ->
                poll.images.getOrNull(index)?.let { image -> onAttachmentClick(image.id) }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
    parts.textPartOrNull()?.takeIf { text -> text.text.isNotBlank() }?.let { text ->
        PinnedText(text = text, safetyWarning = message.safetyWarning)
    }
}

private fun MessageBubbleUi.pinnedPreviewText(fallback: String): String =
    parts.textPartOrNull()
        ?.text
        ?.trim()
        ?.takeIf(String::isNotBlank)
        ?: parts.filterIsInstance<PollUi>().firstOrNull()?.question?.trim()
            ?.takeIf(String::isNotBlank)
        ?: parts.filterIsInstance<FileUi>().firstOrNull()?.fileName?.takeIf(String::isNotBlank)
        ?: parts.filterIsInstance<ContactUi>().firstOrNull()
            ?.let { contact -> contact.displayName ?: contact.phoneNumber }
        ?: fallback

@Preview
@Composable
private fun GroupPinnedMessageBarPreview() {
    SparrowTheme {
        GroupPinnedMessageBar(
            pin = GroupPinUi.Message(
                message = MessageBubbleUi(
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
                pinnedAtEpochMilliseconds = 0L,
                canUnpin = true
            ),
            onUnpinClick = {},
            onClick = {}
        )
    }
}
