package com.cbgm.sparrow.feature.chats.presentation.common.history.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.base.messagepart.ui.model.ContactUi
import com.cbgm.sparrow.core.ui.theme.Alpha
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.attachmentColors
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.attachments.domain.model.SharedContact
import com.cbgm.sparrow.feature.attachments.presentation.component.rememberContactUiState
import com.cbgm.sparrow.feature.attachments.presentation.model.AttachmentUiState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.fake_contact_card
import com.cbgm.sparrow.resources.feature_chats_contact_unavailable
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ContactMessageBubbleBody(
    contactPart: ContactUi,
    onContactClick: (SharedContact) -> Unit
) {
    val attachmentState = rememberContactUiState(contactPart)
    val contact =
        (attachmentState as? AttachmentUiState.Ready)?.value

    Content(
        contact = contact,
        failed = attachmentState is AttachmentUiState.Error,
        onContactClick = onContactClick
    )
}

@Composable
private fun Content(
    contact: SharedContact?,
    failed: Boolean,
    onContactClick: (SharedContact) -> Unit
) {
    Box(
        modifier =
            Modifier
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(
                    Dimens.Base.borderStrokeWidth,
                    MaterialTheme.colorScheme.outlineVariant,
                    MaterialTheme.shapes.medium
                )
                .clickable(enabled = contact != null) {
                    contact?.let(onContactClick)
                }
    ) {
        if (contact == null) {
            if (failed) UnavailableContent() else LoadingContent()
        } else {
            ContactContent(contact = contact)
        }
    }
}

/** The content could not be loaded (for example a pinned message whose attachment is gone): say so, no endless spinner. */
@Composable
private fun UnavailableContent() {
    Text(
        text = stringResource(Res.string.feature_chats_contact_unavailable),
        modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.large),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun LoadingContent() {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.spacing.large),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(Dimens.MessageAttachment.loadingIndicatorSize),
            strokeWidth = Dimens.Base.progressIndicatorStrokeWidth
        )
    }
}

@Composable
private fun ContactContent(
    contact: SharedContact
) {
    Column(modifier = Modifier.width(Dimens.MessageBubble.staticBubbleSize)) {
        FakeContactPreview(
            contact = contact,
            modifier = Modifier.aspectRatio(CONTACT_PREVIEW_ASPECT_RATIO)
        )

        Row(
            modifier =
                Modifier.padding(
                    horizontal = MaterialTheme.spacing.base,
                    vertical = MaterialTheme.spacing.small
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.base)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.micro)
            ) {
                contact.displayName
                    ?.takeIf(String::isNotBlank)
                    ?.let { name ->
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                Text(
                    text = contact.phoneNumber,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = Alpha.OpaqueText),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Default.PersonAdd,
                contentDescription = null,
                tint = MaterialTheme.attachmentColors.contact
            )
        }
    }
}

@Composable
private fun FakeContactPreview(
    contact: SharedContact,
    modifier: Modifier = Modifier
) {
    Box(
        modifier =
            modifier
                .clip(
                    RoundedCornerShape(
                        topStart = MaterialTheme.shapes.medium.topStart,
                        topEnd = MaterialTheme.shapes.medium.topEnd,
                        bottomStart = CornerSize(Dimens.Base.zero),
                        bottomEnd = CornerSize(Dimens.Base.zero)
                    )
                )
                .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Image(
            painter = painterResource(Res.drawable.fake_contact_card),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier =
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = MaterialTheme.spacing.base)
                    .size(Dimens.MessageAttachment.previewSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = contact.initial(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

private fun SharedContact.initial(): String =
    displayName
        ?.trim()
        ?.firstOrNull()
        ?.uppercase()
        ?: phoneNumber
            .trim()
            .firstOrNull()
            ?.uppercase()
        ?: "?"

@Preview
@Composable
private fun ContactMessageBubbleBodyPreview() {
    SparrowTheme {
        ContactMessageBubbleBody(
            contactPart = ContactUi(id = "preview-contact"),
            onContactClick = {}
        )
    }
}

private const val CONTACT_PREVIEW_ASPECT_RATIO = 1.6f
