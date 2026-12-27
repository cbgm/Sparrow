package com.cbgm.sparrow.feature.identity.presentation.changenumber

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.SparrowApprovalButton
import com.cbgm.sparrow.core.ui.component.SparrowInputField
import com.cbgm.sparrow.core.ui.component.SparrowScrollScaffold
import com.cbgm.sparrow.core.ui.component.SparrowTopBar
import com.cbgm.sparrow.core.ui.component.screenContentPadding
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.identity.presentation.changenumber.model.ChangePhoneNumberUiEvent
import com.cbgm.sparrow.feature.identity.presentation.changenumber.model.ChangePhoneNumberUiState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_back
import com.cbgm.sparrow.resources.base_phone_number
import com.cbgm.sparrow.resources.feature_identity_change_number_contacts
import com.cbgm.sparrow.resources.feature_identity_change_number_continue
import com.cbgm.sparrow.resources.feature_identity_change_number_heading
import com.cbgm.sparrow.resources.feature_identity_change_number_keeps
import com.cbgm.sparrow.resources.feature_identity_change_number_old
import com.cbgm.sparrow.resources.feature_identity_change_number_title
import org.jetbrains.compose.resources.stringResource

@Composable
fun ChangePhoneNumberScreen(
    uiState: ChangePhoneNumberUiState,
    onUiEvent: (ChangePhoneNumberUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    SparrowScrollScaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { containerColor ->
            SparrowTopBar(
                containerColor = containerColor,
                title = { Text(text = stringResource(Res.string.feature_identity_change_number_title)) },
                navigationIcon = {
                    IconButton(onClick = { onUiEvent(ChangePhoneNumberUiEvent.BackClicked) }) {
                        Icon(SparrowIcons.ArrowBack, contentDescription = stringResource(Res.string.base_back))
                    }
                }
            )
        },
        bottomBar = { containerColor ->
            Surface(color = containerColor) {
                SparrowApprovalButton(
                    onClick = { onUiEvent(ChangePhoneNumberUiEvent.ContinueClicked) },
                    text = stringResource(Res.string.feature_identity_change_number_continue),
                    enabled = uiState.canContinue,
                    modifier =
                        Modifier
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(MaterialTheme.spacing.screenPadding)
                )
            }
        }
    ) { innerPadding, scrollState ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(screenContentPadding(innerPadding)),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)
        ) {
            Text(
                text = stringResource(Res.string.feature_identity_change_number_heading),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            SparrowInputField(
                value = uiState.phoneNumber,
                onValueChange = { value -> onUiEvent(ChangePhoneNumberUiEvent.PhoneNumberChanged(value)) },
                label = stringResource(Res.string.base_phone_number),
                isSingleLine = true,
                isEnabled = !uiState.isSaving,
                isError = uiState.errorMessage != null,
                errorText = uiState.errorMessage.orEmpty(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onUiEvent(ChangePhoneNumberUiEvent.ContinueClicked) })
            )
            InfoText(stringResource(Res.string.feature_identity_change_number_keeps))
            InfoText(stringResource(Res.string.feature_identity_change_number_contacts))
            InfoText(stringResource(Res.string.feature_identity_change_number_old))
        }
    }
}

@Composable
private fun InfoText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Preview
@Composable
private fun ChangePhoneNumberScreenPreview() {
    SparrowTheme {
        ChangePhoneNumberScreen(
            uiState = ChangePhoneNumberUiState(phoneNumber = "+49 160 9876543"),
            onUiEvent = {}
        )
    }
}
