package com.cbgm.sparrow.feature.settings.presentation.applock.model

import com.cbgm.sparrow.feature.applock.domain.model.AppLockTimeout

sealed interface AppLockSettingsUiEvent {
    data object BackClicked : AppLockSettingsUiEvent

    data object TimeoutPickerOpened : AppLockSettingsUiEvent

    data object TimeoutPickerDismissed : AppLockSettingsUiEvent

    data class TimeoutSelected(
        val timeout: AppLockTimeout
    ) : AppLockSettingsUiEvent

    data object FailedAttemptLimitPickerOpened : AppLockSettingsUiEvent

    data object FailedAttemptLimitPickerDismissed : AppLockSettingsUiEvent

    data class FailedAttemptLimitSelected(
        val attempts: Int?
    ) : AppLockSettingsUiEvent

    data class PatternEditorOpened(
        val type: AppLockPatternType
    ) : AppLockSettingsUiEvent

    data object PatternEditorDismissed : AppLockSettingsUiEvent

    data class PatternDrawn(
        val pattern: List<Int>
    ) : AppLockSettingsUiEvent
}
