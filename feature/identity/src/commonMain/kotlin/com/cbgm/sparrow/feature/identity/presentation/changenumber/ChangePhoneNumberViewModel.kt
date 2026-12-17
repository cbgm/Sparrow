package com.cbgm.sparrow.feature.identity.presentation.changenumber

import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.identity.domain.usecase.ChangeLocalPhoneNumberUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalPhoneNumberUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.NormalizeLocalPhoneNumberUseCase
import com.cbgm.sparrow.feature.identity.presentation.changenumber.model.ChangePhoneNumberUiEvent
import com.cbgm.sparrow.feature.identity.presentation.changenumber.model.ChangePhoneNumberUiState
import com.cbgm.sparrow.feature.identity.presentation.verification.model.PhoneVerificationResultUi
import com.cbgm.sparrow.feature.messaging.domain.usecase.ClaimPhoneNumberUseCase
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_identity_change_number_done
import com.cbgm.sparrow.resources.feature_identity_change_number_failed
import com.cbgm.sparrow.resources.feature_identity_change_number_same
import com.cbgm.sparrow.resources.feature_identity_phone_number_invalid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/**
 * The new number is verified by SMS like at the start; only then it replaces the old one. The verification is then
 * claimed at the Control Planes for the new number, and the contacts are told by orchestration.
 */
class ChangePhoneNumberViewModel(
    private val getLocalPhoneNumber: GetLocalPhoneNumberUseCase,
    private val normalizePhoneNumber: NormalizeLocalPhoneNumberUseCase,
    private val changeLocalPhoneNumber: ChangeLocalPhoneNumberUseCase,
    private val claimPhoneNumber: ClaimPhoneNumberUseCase
) : BaseViewModel() {
    private val _uiState = MutableStateFlow(ChangePhoneNumberUiState())
    val uiState: StateFlow<ChangePhoneNumberUiState> = _uiState.asStateFlow()

    fun onUiEvent(event: ChangePhoneNumberUiEvent) {
        when (event) {
            is ChangePhoneNumberUiEvent.PhoneNumberChanged ->
                _uiState.update { it.copy(phoneNumber = event.value, errorMessage = null) }
            ChangePhoneNumberUiEvent.ContinueClicked -> verify()
            ChangePhoneNumberUiEvent.BackClicked -> navigator.popBackStack()
        }
    }

    fun onPhoneVerification(result: PhoneVerificationResultUi) {
        val phoneNumber = _uiState.value.phoneToVerify ?: return
        _uiState.update { it.copy(phoneToVerify = null) }
        if (result == PhoneVerificationResultUi.Verified) save(phoneNumber)
    }

    private fun verify() {
        val state = _uiState.value
        if (!state.canContinue) return
        viewModelScope.launch {
            val phoneNumber = normalizePhoneNumber(state.phoneNumber).getOrNull()
            val current = getLocalPhoneNumber().getOrNull()?.let { number -> normalizePhoneNumber(number).getOrNull() }
            val error =
                when {
                    phoneNumber == null -> getString(Res.string.feature_identity_phone_number_invalid)
                    phoneNumber == current -> getString(Res.string.feature_identity_change_number_same)
                    else -> null
                }
            _uiState.update { it.copy(errorMessage = error, phoneToVerify = phoneNumber.takeIf { error == null }) }
        }
    }

    private fun save(phoneNumber: String) {
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            changeLocalPhoneNumber(phoneNumber)
                .onSuccess {
                    claimPhoneNumber(phoneNumber)
                    SparrowLog.hint(getString(Res.string.feature_identity_change_number_done))
                    navigator.popBackStack()
                }.onFailure {
                    _uiState.update { state -> state.copy(isSaving = false) }
                    SparrowLog.showError(getString(Res.string.feature_identity_change_number_failed))
                }
        }
    }
}
