package com.cbgm.sparrow.feature.applock.domain.model

enum class AppLockFailedAttemptLimit(
    val attempts: Int?
) {
    DISABLED(null),
    THREE(3),
    FIVE(5),
    TEN(10);

    companion object {
        fun fromAttempts(attempts: Int?): AppLockFailedAttemptLimit =
            entries.firstOrNull { it.attempts == attempts } ?: DISABLED
    }
}
