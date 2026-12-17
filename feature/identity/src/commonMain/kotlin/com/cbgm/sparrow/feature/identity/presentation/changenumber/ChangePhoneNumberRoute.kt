package com.cbgm.sparrow.feature.identity.presentation.changenumber

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.feature.identity.presentation.verification.component.PhoneVerificationDialog
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ChangePhoneNumberRoute(
    modifier: Modifier = Modifier,
    viewModel: ChangePhoneNumberViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ChangePhoneNumberScreen(
        uiState = uiState,
        onUiEvent = viewModel::onUiEvent,
        modifier = modifier
    )
    PhoneVerificationDialog(phoneNumber = uiState.phoneToVerify, onResult = viewModel::onPhoneVerification)
}
