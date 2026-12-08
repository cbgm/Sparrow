package com.cbgm.sparrow.feature.applock.presentation.model

sealed interface AppLockUiState {
    data object Loading : AppLockUiState

    sealed interface LockScreen : AppLockUiState

    data class Locked(
        val isVerifyingPattern: Boolean = false,
        val patternError: PatternError? = null
    ) : LockScreen

    data object Wiping : LockScreen

    data object Wiped : LockScreen

    data object Unlocked : AppLockUiState
}

enum class PatternError {
    TOO_SHORT,
    NO_MATCH,
    VERIFICATION_FAILED,
    WIPE_FAILED
}
