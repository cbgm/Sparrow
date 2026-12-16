package com.cbgm.sparrow.feature.settings.presentation.applock.model

import com.cbgm.sparrow.feature.applock.domain.model.AppLockConfiguration
import com.cbgm.sparrow.feature.applock.domain.model.AppLockTimeout

data class AppLockSettingsUiState(
    val settings: AppLockConfiguration = AppLockConfiguration(enabled = false, timeout = AppLockTimeout.DEFAULT),
    val isTimeoutPickerVisible: Boolean = false,
    val isFailedAttemptLimitPickerVisible: Boolean = false,
    val editor: PatternEditorState? = null,
    val actionError: AppLockSettingsActionError? = null
)

data class PatternEditorState(
    val type: AppLockPatternType,
    val mode: PatternEditorMode = PatternEditorMode.SETUP,
    val firstPattern: List<Int>? = null,
    val isSaving: Boolean = false,
    val error: AppLockPatternEditorError? = null
)

enum class PatternEditorMode {
    SETUP,
    REMOVE
}

enum class AppLockPatternType {
    UNLOCK,
    WIPE
}

enum class AppLockPatternEditorError {
    TOO_SHORT,
    MISMATCH,
    SAME_AS_UNLOCK,
    SAVE_FAILED,
    DOES_NOT_MATCH,
    VERIFY_FAILED
}

enum class AppLockSettingsActionError {
    SAVE_SETTING_FAILED,
    REMOVE_PATTERN_FAILED
}
