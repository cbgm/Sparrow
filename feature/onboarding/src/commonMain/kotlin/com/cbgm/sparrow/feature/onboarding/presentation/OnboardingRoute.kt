package com.cbgm.sparrow.feature.onboarding.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.feature.backup.presentation.restore.BackupRestoreDialogs
import com.cbgm.sparrow.feature.backup.presentation.restore.BackupRestoreViewModel
import com.cbgm.sparrow.feature.identity.device.PhoneNumberHintLauncher
import com.cbgm.sparrow.feature.identity.device.PhoneNumberHintResult
import com.cbgm.sparrow.feature.identity.presentation.create.IdentityCreateViewModel
import com.cbgm.sparrow.feature.identity.presentation.create.model.IdentityCreateUiState
import com.cbgm.sparrow.feature.identity.presentation.verification.component.PhoneVerificationDialog
import com.cbgm.sparrow.feature.onboarding.device.AutomaticPhoneNumberReader
import com.cbgm.sparrow.feature.onboarding.device.AutomaticPhoneNumberResult
import com.cbgm.sparrow.feature.onboarding.device.BatteryExemptionRequester
import com.cbgm.sparrow.feature.onboarding.device.OnboardingPermissionRequester
import com.cbgm.sparrow.feature.onboarding.presentation.model.OnboardingPage
import com.cbgm.sparrow.feature.onboarding.presentation.model.OnboardingUiEvent
import com.cbgm.sparrow.feature.onboarding.presentation.tour.KeyFeatureTour
import com.cbgm.sparrow.feature.onboarding.presentation.tour.TourIntro
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun OnboardingRoute(
    onComplete: () -> Unit,
    viewModel: OnboardingViewModel = koinViewModel(),
    identityViewModel: IdentityCreateViewModel = koinViewModel(),
    restoreViewModel: BackupRestoreViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val identityState by identityViewModel.uiState.collectAsStateWithLifecycle()
    // New identity and restore share one phone verification.
    val createPhone by identityViewModel.phoneToVerify.collectAsStateWithLifecycle()
    val restorePhone by restoreViewModel.phoneToVerify.collectAsStateWithLifecycle()

    LifecycleResumeEffect(identityViewModel) {
        identityViewModel.refreshIdentity()
        onPauseOrDispose { }
    }
    LaunchedEffect(identityState) {
        if (identityState == IdentityCreateUiState.Completed) viewModel.onUiEvent(OnboardingUiEvent.IdentityCreated)
    }
    LaunchedEffect(state.tourFinished) {
        if (state.tourFinished) onComplete()
    }

    OnboardingPermissionRequester(
        requestId = state.permissionRequestId,
        onResult = viewModel::onPermissionsResult
    )
    BatteryExemptionRequester(
        requestId = state.batteryExemptionRequestId,
        onResult = viewModel::onBatteryExemptionResult
    )
    AutomaticPhoneNumberReader(
        requestId = state.automaticPhoneRequestId,
        enabled = state.page == OnboardingPage.PHONE && state.phonePermissionGranted,
        onResult = { result ->
            when (result) {
                is AutomaticPhoneNumberResult.Found -> identityViewModel.onSuggestedPhoneNumber(result.phoneNumber)
                is AutomaticPhoneNumberResult.Failed -> identityViewModel.onPhoneNumberHintFailed()
                AutomaticPhoneNumberResult.Unavailable -> Unit
            }
        }
    )
    PhoneNumberHintLauncher(
        requestId = state.phoneNumberHintRequestId,
        enabled = state.page == OnboardingPage.PHONE,
        onResult = { result ->
            when (result) {
                is PhoneNumberHintResult.Selected -> identityViewModel.onSuggestedPhoneNumber(result.phoneNumber)
                is PhoneNumberHintResult.Failed -> identityViewModel.onPhoneNumberHintFailed()
                PhoneNumberHintResult.Unavailable, PhoneNumberHintResult.Cancelled -> Unit
            }
        }
    )

    if (state.showsTourIntro) {
        TourIntro(onUiEvent = viewModel::onUiEvent)
        return
    }

    state.tourStep?.let { step ->
        KeyFeatureTour(step = step, onUiEvent = viewModel::onUiEvent)
        return
    }

    OnboardingScreen(
        state = state,
        identityState = identityState,
        onRestoreIdentity = {
            (identityState as? IdentityCreateUiState.Form)?.let { form ->
                restoreViewModel.start(phoneNumber = form.phoneNumber, name = form.name)
            }
        },
        onIdentityUiEvent = identityViewModel::onUiEvent,
        onUiEvent = viewModel::onUiEvent
    )
    BackupRestoreDialogs(
        viewModel = restoreViewModel,
        onRestored = {
            viewModel.onUiEvent(OnboardingUiEvent.IdentityRestored)
            identityViewModel.refreshIdentity()
        }
    )
    PhoneVerificationDialog(
        phoneNumber = createPhone ?: restorePhone,
        onResult = { result ->
            if (createPhone != null) {
                identityViewModel.onPhoneVerification(result)
            } else {
                restoreViewModel.onPhoneVerification(result)
            }
        }
    )
}
