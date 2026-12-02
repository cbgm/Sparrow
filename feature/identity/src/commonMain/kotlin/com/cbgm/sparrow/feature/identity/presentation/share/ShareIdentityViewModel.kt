package com.cbgm.sparrow.feature.identity.presentation.share

import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.error.userFacingError
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.identity.domain.usecase.CreateSharedIdentityUseCase
import com.cbgm.sparrow.feature.identity.presentation.share.model.ShareIdentityUiEvent
import com.cbgm.sparrow.feature.identity.presentation.share.model.ShareIdentityUiState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_identity_error_share_failed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ShareIdentityViewModel(
    private val createSharedIdentity: CreateSharedIdentityUseCase
) : BaseViewModel() {
    private val _uiState = MutableStateFlow(ShareIdentityUiState())

    val uiState: StateFlow<ShareIdentityUiState> = _uiState.asStateFlow()

    init {
        generateSharedIdentity()
    }

    fun onUiEvent(event: ShareIdentityUiEvent) {
        when (event) {
            ShareIdentityUiEvent.GenerateClicked -> generateSharedIdentity()
            ShareIdentityUiEvent.BackClicked -> navigateBack()
            ShareIdentityUiEvent.ShareClicked -> Unit
        }
    }

    private fun navigateBack() {
        navigator.popBackStack()
    }

    private fun generateSharedIdentity() {
        if (_uiState.value.isGenerating) {
            return
        }

        _uiState.update { current ->
            current.copy(
                isGenerating = true,
                encodedIdentity = null,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            createSharedIdentity()
                .onSuccess { encodedIdentity ->
                    _uiState.update { current ->
                        current.copy(
                            isGenerating = false,
                            encodedIdentity = encodedIdentity,
                            errorMessage = null
                        )
                    }
                }.onFailure { error ->
                    _uiState.update { current ->
                        current.copy(
                            isGenerating = false,
                            encodedIdentity = null,
                            errorMessage = userFacingError("ShareIdentityViewModel", error, Res.string.feature_identity_error_share_failed)
                        )
                    }
                }
        }
    }
}
