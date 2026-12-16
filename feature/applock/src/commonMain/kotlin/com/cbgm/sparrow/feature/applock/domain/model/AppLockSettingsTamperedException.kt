package com.cbgm.sparrow.feature.applock.domain.model

class AppLockSettingsTamperedException(
    cause: Throwable? = null
) : IllegalStateException("App Lock settings integrity validation failed", cause)
