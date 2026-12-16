package com.cbgm.sparrow.feature.contacts.presentation.details

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.FeedbackBubble
import com.cbgm.sparrow.core.ui.component.SparrowScrollScaffold
import com.cbgm.sparrow.core.ui.device.clipboard.rememberClipboardWriter
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.contacts.presentation.details.components.ContactDetailPage
import com.cbgm.sparrow.feature.contacts.presentation.details.components.ContactDetailsBody
import com.cbgm.sparrow.feature.contacts.presentation.details.components.ContactDetailsPreviewData
import com.cbgm.sparrow.feature.contacts.presentation.details.components.ContactDetailsTopBar
import com.cbgm.sparrow.feature.contacts.presentation.details.model.ContactDetailsUiEvent
import com.cbgm.sparrow.feature.contacts.presentation.details.model.ContactDetailsUiState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_phone_numbers
import com.cbgm.sparrow.resources.common_copied
import com.cbgm.sparrow.resources.feature_contacts_contact_details
import com.cbgm.sparrow.resources.feature_contacts_sparrow_identity
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun ContactDetailsScreen(
    uiState: ContactDetailsUiState,
    onUiEvent: (ContactDetailsUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val contactId = (uiState as? ContactDetailsUiState.Content)?.contact?.id
    var page by rememberSaveable(contactId) { mutableStateOf(ContactDetailPage.Overview) }
    val clipboardWriter = rememberClipboardWriter()
    var copiedEvent by remember { mutableIntStateOf(0) }
    val title =
        when (uiState) {
            is ContactDetailsUiState.Content -> when (page) {
                ContactDetailPage.Overview -> ""
                ContactDetailPage.Phones -> stringResource(Res.string.base_phone_numbers)
                ContactDetailPage.Identity -> stringResource(Res.string.feature_contacts_sparrow_identity)
            }

            else ->
                stringResource(Res.string.feature_contacts_contact_details)
        }

    SparrowScrollScaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { containerColor ->
            ContactDetailsTopBar(
                title = title,
                containerColor = containerColor,
                onBack = {
                    if (page == ContactDetailPage.Overview) {
                        onUiEvent(ContactDetailsUiEvent.BackClicked)
                    } else {
                        page = ContactDetailPage.Overview
                    }
                }
            )
        }
    ) { innerPadding, scrollState ->
        LaunchedEffect(page) { scrollState.scrollTo(0) }
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            ContactDetailsBody(
                uiState = uiState,
                innerPadding = innerPadding,
                scrollState = scrollState,
                onBack = { onUiEvent(ContactDetailsUiEvent.BackClicked) },
                onRetry = { onUiEvent(ContactDetailsUiEvent.RetryClicked) },
                onShareContact = { onUiEvent(ContactDetailsUiEvent.ShareContactClicked) },
                onVerifyIdentity = { onUiEvent(ContactDetailsUiEvent.VerifyIdentityClicked) },
                onMediaAndFiles = { onUiEvent(ContactDetailsUiEvent.MediaAndFilesClicked) },
                onAddDeviceContact = { onUiEvent(ContactDetailsUiEvent.AddToPhoneBookClicked) },
                onCopyPhoneNumber = { number ->
                    clipboardWriter.copyText(number)
                    copiedEvent++
                },
                page = page,
                onPageSelected = { page = it }
            )

            // Same "Copied" bubble as the identity screens: holding a phone number copies it.
            if (copiedEvent > 0) {
                LaunchedEffect(copiedEvent) {
                    delay(1000.milliseconds)
                    copiedEvent = 0
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = innerPadding.calculateBottomPadding() + MaterialTheme.spacing.large)
                ) {
                    FeedbackBubble(
                        text = stringResource(Res.string.common_copied),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun PreviewContactDetailsScreen() {
    SparrowTheme {
        ContactDetailsScreen(
            uiState = ContactDetailsUiState.Content(
                contact = ContactDetailsPreviewData.contact,
                safetyNumber = ContactDetailsPreviewData.safetyNumber
            ),
            onUiEvent = {}
        )
    }
}
