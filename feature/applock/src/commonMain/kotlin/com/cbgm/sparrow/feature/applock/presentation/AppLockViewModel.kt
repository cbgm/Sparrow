package com.cbgm.sparrow.feature.applock.presentation

import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.applock.domain.model.AppLockPattern
import com.cbgm.sparrow.feature.applock.domain.model.AppLockUnlockResult
import com.cbgm.sparrow.feature.applock.domain.repository.AppLockSettingsTamperedException
import com.cbgm.sparrow.feature.applock.domain.usecase.ObserveAppLockIntegrityUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.ObserveAppLockRequiredUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.UnlockAppUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.UnlockWithPatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.WipeAppDataUseCase
import com.cbgm.sparrow.feature.applock.presentation.model.AppLockUiState
import com.cbgm.sparrow.feature.applock.presentation.model.PatternError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The lock screen. A wrong pattern keeps the app locked; the wipe pattern, reaching the failed-attempt limit or settings
 * that were altered or cannot be read erase the app data at once.
 */
class AppLockViewModel(
    private val observeAppLockRequired: ObserveAppLockRequiredUseCase,
    private val observeAppLockIntegrity: ObserveAppLockIntegrityUseCase,
    private val unlockWithPattern: UnlockWithPatternUseCase,
    private val unlockApp: UnlockAppUseCase,
    private val wipeAppData: WipeAppDataUseCase
) : BaseViewModel() {
    private val logger = SparrowLog.withTag("AppLockViewModel")
    private val _uiState = MutableStateFlow<AppLockUiState>(AppLockUiState.Loading)
    val uiState: StateFlow<AppLockUiState> = _uiState.asStateFlow()

    init {
        monitorSettingsIntegrity()
        resolveLockState()
    }

    fun onPatternDrawn(pattern: List<Int>) {
        val state = _uiState.value as? AppLockUiState.Locked ?: return
        if (state.isVerifyingPattern) return
        if (pattern.size < AppLockPattern.MIN_LENGTH) {
            _uiState.value = state.copy(patternError = PatternError.TOO_SHORT)
            return
        }
        _uiState.value = state.copy(isVerifyingPattern = true, patternError = null)
        viewModelScope.launch {
            unlockWithPattern(pattern).fold(onSuccess = ::handleUnlockResult, onFailure = ::handleUnlockFailure)
        }
    }

    private fun handleUnlockResult(result: AppLockUnlockResult) {
        if (_uiState.value !is AppLockUiState.Locked) return
        when (result) {
            AppLockUnlockResult.UNLOCKED -> _uiState.value = AppLockUiState.Unlocked
            AppLockUnlockResult.WIPE,
            AppLockUnlockResult.LIMIT_REACHED -> wipe()
            AppLockUnlockResult.NO_MATCH -> _uiState.value = AppLockUiState.Locked(patternError = PatternError.NO_MATCH)
        }
    }

    private fun handleUnlockFailure(error: Throwable) {
        if (_uiState.value !is AppLockUiState.Locked) return
        if (error is AppLockSettingsTamperedException) {
            wipe()
        } else {
            _uiState.value = AppLockUiState.Locked(patternError = PatternError.VERIFICATION_FAILED)
        }
    }

    private fun resolveLockState() {
        viewModelScope.launch {
            try {
                // Without a lock the process counts as unlocked, so turning the lock on later does not lock at once.
                if (observeAppLockRequired().first()) {
                    setInitialState(AppLockUiState.Locked())
                } else {
                    unlockApp()
                    setInitialState(AppLockUiState.Unlocked)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: AppLockSettingsTamperedException) {
                logger.error(error) { "App-lock settings were altered or removed" }
                wipe()
            } catch (error: Exception) {
                logger.error(error) { "Could not resolve app-lock state" }
                setInitialState(AppLockUiState.Locked(patternError = PatternError.VERIFICATION_FAILED))
            }
        }
    }

    private fun monitorSettingsIntegrity() {
        viewModelScope.launch {
            try {
                observeAppLockIntegrity().collect()
            } catch (error: CancellationException) {
                throw error
            } catch (error: AppLockSettingsTamperedException) {
                logger.error(error) { "App-lock settings were altered or removed" }
                wipe()
            } catch (error: Exception) {
                logger.error(error) { "Could not validate app-lock settings integrity" }
            }
        }
    }

    // A lost Keystore key counts as tampering too: it cannot be told apart, and the verifier is unreadable either way.
    private fun wipe() {
        val state = _uiState.value
        if (state is AppLockUiState.Wiping || state is AppLockUiState.Wiped) return
        _uiState.value = AppLockUiState.Wiping
        viewModelScope.launch {
            // On Android the process usually ends during the wipe; reaching the result is the iOS case or a refusal.
            _uiState.value =
                if (wipeAppData().isSuccess) AppLockUiState.Wiped else AppLockUiState.Locked(patternError = PatternError.WIPE_FAILED)
        }
    }

    private fun setInitialState(state: AppLockUiState) {
        if (_uiState.value == AppLockUiState.Loading) _uiState.value = state
    }
}
