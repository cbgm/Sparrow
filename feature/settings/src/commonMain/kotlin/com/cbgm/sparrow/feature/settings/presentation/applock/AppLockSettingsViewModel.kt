package com.cbgm.sparrow.feature.settings.presentation.applock

import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.applock.domain.model.AppLockPattern
import com.cbgm.sparrow.feature.applock.domain.model.AppLockTimeout
import com.cbgm.sparrow.feature.applock.domain.repository.AppLockPatternMatch
import com.cbgm.sparrow.feature.applock.domain.repository.WipePatternMustDifferException
import com.cbgm.sparrow.feature.applock.domain.usecase.ObserveAppLockConfigurationUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.RemoveAppLockUnlockPatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.RemoveAppLockWipePatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.SaveAppLockUnlockPatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.SaveAppLockWipePatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.SetAppLockTimeoutUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.SetAppLockWipeAfterFailedAttemptsUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.VerifyAppLockPatternUseCase
import com.cbgm.sparrow.feature.settings.presentation.applock.model.AppLockPatternEditorError
import com.cbgm.sparrow.feature.settings.presentation.applock.model.AppLockPatternType
import com.cbgm.sparrow.feature.settings.presentation.applock.model.AppLockSettingsActionError
import com.cbgm.sparrow.feature.settings.presentation.applock.model.AppLockSettingsUiEvent
import com.cbgm.sparrow.feature.settings.presentation.applock.model.AppLockSettingsUiState
import com.cbgm.sparrow.feature.settings.presentation.applock.model.PatternEditorMode
import com.cbgm.sparrow.feature.settings.presentation.applock.model.PatternEditorState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AppLockSettingsViewModel(
    observeAppLockConfiguration: ObserveAppLockConfigurationUseCase,
    private val setAppLockTimeout: SetAppLockTimeoutUseCase,
    private val setAppLockWipeAfterFailedAttempts: SetAppLockWipeAfterFailedAttemptsUseCase,
    private val saveUnlockPattern: SaveAppLockUnlockPatternUseCase,
    private val saveWipePattern: SaveAppLockWipePatternUseCase,
    private val removeUnlockPattern: RemoveAppLockUnlockPatternUseCase,
    private val removeWipePattern: RemoveAppLockWipePatternUseCase,
    private val verifyPattern: VerifyAppLockPatternUseCase
) : BaseViewModel() {
    private val logger = SparrowLog.withTag("AppLockSettingsViewModel")
    private val _uiState = MutableStateFlow(AppLockSettingsUiState())
    val uiState: StateFlow<AppLockSettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeAppLockConfiguration().collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
    }

    fun onUiEvent(event: AppLockSettingsUiEvent) {
        when (event) {
            AppLockSettingsUiEvent.BackClicked -> navigator.popBackStack()
            AppLockSettingsUiEvent.TimeoutPickerOpened -> showTimeoutPicker()
            AppLockSettingsUiEvent.TimeoutPickerDismissed -> dismissTimeoutPicker()
            is AppLockSettingsUiEvent.TimeoutSelected -> setTimeout(event.timeout)
            AppLockSettingsUiEvent.FailedAttemptLimitPickerOpened -> showFailedAttemptLimitPicker()
            AppLockSettingsUiEvent.FailedAttemptLimitPickerDismissed -> dismissFailedAttemptLimitPicker()
            is AppLockSettingsUiEvent.FailedAttemptLimitSelected -> setWipeAfterFailedAttempts(event.attempts)
            is AppLockSettingsUiEvent.PatternEditorOpened -> openPatternEditor(event.type)
            AppLockSettingsUiEvent.PatternEditorDismissed -> dismissPatternEditor()
            is AppLockSettingsUiEvent.PatternDrawn -> onPatternDrawn(event.pattern)
        }
    }

    private fun showTimeoutPicker() {
        _uiState.update { it.copy(isTimeoutPickerVisible = true, actionError = null) }
    }

    private fun dismissTimeoutPicker() {
        _uiState.update { it.copy(isTimeoutPickerVisible = false) }
    }

    private fun showFailedAttemptLimitPicker() {
        if (!_uiState.value.settings.enabled) return
        _uiState.update { it.copy(isFailedAttemptLimitPickerVisible = true, actionError = null) }
    }

    private fun dismissFailedAttemptLimitPicker() {
        _uiState.update { it.copy(isFailedAttemptLimitPickerVisible = false) }
    }

    private fun setWipeAfterFailedAttempts(attempts: Int?) {
        dismissFailedAttemptLimitPicker()
        viewModelScope.launch {
            setAppLockWipeAfterFailedAttempts(attempts).onFailure { error ->
                logger.error(error) { "Could not update failed-pattern wipe limit" }
                _uiState.update { it.copy(actionError = AppLockSettingsActionError.SAVE_SETTING_FAILED) }
            }
        }
    }

    private fun setTimeout(timeout: AppLockTimeout) {
        dismissTimeoutPicker()
        viewModelScope.launch {
            setAppLockTimeout(timeout).onFailure { error ->
                logger.error(error) { "Could not update app-lock timeout" }
                _uiState.update { it.copy(actionError = AppLockSettingsActionError.SAVE_SETTING_FAILED) }
            }
        }
    }

    private fun openPatternEditor(type: AppLockPatternType) {
        val settings = _uiState.value.settings
        if (type == AppLockPatternType.WIPE && !settings.enabled) return
        val isConfigured = when (type) {
            AppLockPatternType.UNLOCK -> settings.enabled
            AppLockPatternType.WIPE -> settings.hasWipePattern
        }
        _uiState.update {
            it.copy(
                editor = PatternEditorState(
                    type = type,
                    mode = if (isConfigured) PatternEditorMode.REMOVE else PatternEditorMode.SETUP
                ),
                actionError = null
            )
        }
    }

    private fun dismissPatternEditor() {
        _uiState.update { it.copy(editor = null) }
    }

    private fun onPatternDrawn(pattern: List<Int>) {
        val editor = _uiState.value.editor ?: return
        if (editor.isSaving) return
        if (pattern.size < AppLockPattern.MIN_LENGTH) {
            _uiState.update {
                it.copy(editor = editor.copy(error = AppLockPatternEditorError.TOO_SHORT))
            }
            return
        }

        if (editor.mode == PatternEditorMode.REMOVE) {
            verifyAndRemovePattern(editor, pattern)
            return
        }

        val firstPattern = editor.firstPattern
        if (firstPattern == null) {
            _uiState.update {
                it.copy(editor = editor.copy(firstPattern = pattern, error = null))
            }
            return
        }
        if (firstPattern != pattern) {
            _uiState.update {
                it.copy(
                    editor = editor.copy(
                        firstPattern = null,
                        error = AppLockPatternEditorError.MISMATCH
                    )
                )
            }
            return
        }

        _uiState.update { it.copy(editor = editor.copy(isSaving = true, error = null)) }
        viewModelScope.launch {
            val result = when (editor.type) {
                AppLockPatternType.UNLOCK -> saveUnlockPattern(pattern)
                AppLockPatternType.WIPE -> saveWipePattern(pattern)
            }
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(editor = null, actionError = null) }
                },
                onFailure = { error ->
                    if (error !is WipePatternMustDifferException) {
                        logger.error(error) { "Could not save app-lock pattern" }
                    }
                    _uiState.update { state ->
                        state.copy(
                            editor = state.editor?.copy(
                                isSaving = false,
                                error = if (error is WipePatternMustDifferException) {
                                    AppLockPatternEditorError.SAME_AS_UNLOCK
                                } else {
                                    AppLockPatternEditorError.SAVE_FAILED
                                }
                            )
                        )
                    }
                }
            )
        }
    }

    private fun verifyAndRemovePattern(
        editor: PatternEditorState,
        pattern: List<Int>
    ) {
        _uiState.update { it.copy(editor = editor.copy(isSaving = true, error = null)) }
        viewModelScope.launch {
            val expectedMatch = when (editor.type) {
                AppLockPatternType.UNLOCK -> AppLockPatternMatch.UNLOCK
                AppLockPatternType.WIPE -> AppLockPatternMatch.WIPE
            }
            verifyPattern(pattern).fold(
                onSuccess = { match ->
                    if (match != expectedMatch) {
                        _uiState.update { state ->
                            state.copy(
                                editor = state.editor?.copy(
                                    isSaving = false,
                                    error = AppLockPatternEditorError.DOES_NOT_MATCH
                                )
                            )
                        }
                        return@fold
                    }

                    val removal = when (editor.type) {
                        AppLockPatternType.UNLOCK -> removeUnlockPattern()
                        AppLockPatternType.WIPE -> removeWipePattern()
                    }
                    removal.fold(
                        onSuccess = {
                            _uiState.update { it.copy(editor = null, actionError = null) }
                        },
                        onFailure = { error ->
                            logger.error(error) { "Could not remove app-lock pattern" }
                            _uiState.update {
                                it.copy(editor = null, actionError = AppLockSettingsActionError.REMOVE_PATTERN_FAILED)
                            }
                        }
                    )
                },
                onFailure = { error ->
                    logger.error(error) { "Could not verify app-lock pattern for removal" }
                    _uiState.update { state ->
                        state.copy(
                            editor = state.editor?.copy(
                                isSaving = false,
                                error = AppLockPatternEditorError.VERIFY_FAILED
                            )
                        )
                    }
                }
            )
        }
    }
}
