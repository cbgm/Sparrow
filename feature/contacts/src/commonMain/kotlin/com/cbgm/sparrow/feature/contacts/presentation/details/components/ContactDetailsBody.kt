package com.cbgm.sparrow.feature.contacts.presentation.details.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.contacts.presentation.details.model.ContactDetailsUiState

@Composable
internal fun ContactDetailsBody(
    uiState: ContactDetailsUiState,
    innerPadding: PaddingValues,
    scrollState: ScrollState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onShareContact: () -> Unit,
    onVerifyIdentity: () -> Unit,
    onMediaAndFiles: () -> Unit,
    onAddDeviceContact: () -> Unit,
    onCopyPhoneNumber: (String) -> Unit,
    page: ContactDetailPage = ContactDetailPage.Overview,
    onPageSelected: (ContactDetailPage) -> Unit = {}
) {
    when (uiState) {
        ContactDetailsUiState.Loading ->
            ContactDetailsLoadingContent(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
            )

        ContactDetailsUiState.NotFound ->
            ContactDetailsNotFoundContent(
                onBack = onBack,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(MaterialTheme.spacing.medium)
            )

        is ContactDetailsUiState.Content ->
            ContactDetailsContent(
                contact = uiState.contact,
                safetyNumber = uiState.safetyNumber,
                onShareContact = onShareContact,
                onVerifyIdentity = onVerifyIdentity,
                onMediaAndFiles = onMediaAndFiles,
                onAddDeviceContact = onAddDeviceContact,
                page = page,
                onPageSelected = onPageSelected,
                scrollState = scrollState,
                innerPadding = innerPadding,
                onCopyPhoneNumber = onCopyPhoneNumber,
                modifier = Modifier.fillMaxSize()
            )

        is ContactDetailsUiState.Error ->
            ContactDetailsErrorContent(
                message = uiState.message,
                onRetry = onRetry,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(MaterialTheme.spacing.screenPadding)
            )
    }
}

@Preview
@Composable
private fun ContactDetailsBodyPreview() {
    SparrowTheme {
        ContactDetailsBody(
            uiState = ContactDetailsUiState.Content(
                ContactDetailsPreviewData.contact,
                ContactDetailsPreviewData.safetyNumber
            ),
            innerPadding = PaddingValues(),
            scrollState = rememberScrollState(),
            onBack = {},
            onRetry = {},
            onShareContact = {},
            onVerifyIdentity = {},
            onMediaAndFiles = {},
            onAddDeviceContact = {},
            onCopyPhoneNumber = {}
        )
    }
}
