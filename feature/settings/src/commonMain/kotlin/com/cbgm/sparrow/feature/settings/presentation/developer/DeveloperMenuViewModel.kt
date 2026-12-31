package com.cbgm.sparrow.feature.settings.presentation.developer

import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.identity.domain.usecase.DiscardIdentityKeyStoreKeyUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveTransportDiagnosticsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RefreshTransportDiagnosticsUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.ClearLocalDataUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.GetBuildInfoUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.ObserveDeveloperErrorsUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.SetDeveloperEnabledUseCase
import com.cbgm.sparrow.feature.settings.presentation.developer.mapper.toDeveloperMenuUiState
import com.cbgm.sparrow.feature.settings.presentation.developer.model.DeveloperMenuUiEvent
import com.cbgm.sparrow.feature.settings.presentation.developer.model.DeveloperMenuUiState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_settings_clear_local_data_done
import com.cbgm.sparrow.resources.feature_settings_simulate_key_loss_done
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import kotlin.time.Duration.Companion.milliseconds

class DeveloperMenuViewModel(
    private val clearLocalDataUseCase: ClearLocalDataUseCase,
    getBuildInfoUseCase: GetBuildInfoUseCase,
    observeDeveloperErrorsUseCase: ObserveDeveloperErrorsUseCase,
    private val setDeveloperEnabledUseCase: SetDeveloperEnabledUseCase,
    observeTransportDiagnostics: ObserveTransportDiagnosticsUseCase,
    private val refreshTransportDiagnostics: RefreshTransportDiagnosticsUseCase,
    private val discardIdentityKeyStoreKey: DiscardIdentityKeyStoreKeyUseCase
) : BaseViewModel() {
    private val transportDiagnostics = observeTransportDiagnostics()
    private val isClearingLocalData = MutableStateFlow(false)
    private val buildInfo = getBuildInfoUseCase().getOrThrow()
    private val savedErrorCount =
        observeDeveloperErrorsUseCase()
            .map { errors -> errors.size }
            .distinctUntilChanged()

    val uiState: StateFlow<DeveloperMenuUiState> =
        combine(
            transportDiagnostics,
            savedErrorCount,
            isClearingLocalData
        ) { diagnostics, errorCount, isClearing ->
            diagnostics.toDeveloperMenuUiState(
                buildInfo = buildInfo,
                savedErrorCount = errorCount,
                isClearingLocalData = isClearing
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue =
                DeveloperMenuUiState(
                    buildInfo = buildInfo,
                    transportDiagnostics = transportDiagnostics.value
                )
        )

    fun onUiEvent(event: DeveloperMenuUiEvent) {
        when (event) {
            DeveloperMenuUiEvent.BackClicked -> navigator.popBackStack()
            DeveloperMenuUiEvent.NodesClicked -> navigator.navigateTo(AppRoute.DeveloperNodes)
            DeveloperMenuUiEvent.ErrorLogClicked -> navigator.navigateTo(AppRoute.DeveloperErrorLog)
            DeveloperMenuUiEvent.ClearLocalDataClicked -> clearLocalData()
            DeveloperMenuUiEvent.DisableDeveloperModeClicked -> disableDeveloperMode()
            DeveloperMenuUiEvent.SimulateKeyLossClicked -> simulateKeyLoss()
        }
    }

    private fun clearLocalData() {
        if (isClearingLocalData.value) return

        viewModelScope.launch {
            isClearingLocalData.value = true
            try {
                // Only the settings change, so nothing on screen shows it: the hint does.
                clearLocalDataUseCase()
                    .onSuccess { SparrowLog.hint(getString(Res.string.feature_settings_clear_local_data_done)) }
                    .onFailure { error -> SparrowLog.error(TAG, "Local data could not be cleared", error) }
            } finally {
                isClearingLocalData.value = false
            }
        }
    }

    private fun simulateKeyLoss() {
        viewModelScope.launch {
            discardIdentityKeyStoreKey()
                .onSuccess { SparrowLog.hint(getString(Res.string.feature_settings_simulate_key_loss_done)) }
                .onFailure { error -> SparrowLog.error(TAG, "Key-store key could not be removed", error) }
        }
    }

    private fun disableDeveloperMode() {
        viewModelScope.launch {
            setDeveloperEnabledUseCase(false).onFailure { error ->
                SparrowLog.error(TAG, "Developer mode could not be disabled", error)
                return@launch
            }
            navigator.popBackStack()
        }
    }

    suspend fun refreshTransportDiagnosticsWhileVisible() {
        while (currentCoroutineContext().isActive) {
            refreshTransportDiagnostics()
            delay(DIAGNOSTICS_REFRESH_INTERVAL_MILLISECONDS.milliseconds)
        }
    }

    private companion object {
        const val TAG = "DeveloperMenuViewModel"
        const val DIAGNOSTICS_REFRESH_INTERVAL_MILLISECONDS = 1_000L
    }
}
