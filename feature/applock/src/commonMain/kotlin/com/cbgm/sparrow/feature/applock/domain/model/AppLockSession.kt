package com.cbgm.sparrow.feature.applock.domain.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether this process has been unlocked. It lives in memory only, so every new process (also one Android
 * restarted in the background) starts locked.
 *
 * Going to the background and coming back are decided at once, without reading the stored settings: the settings
 * are kept here by [updateSettings], so nothing can be cut off or be too late when the app is left quickly.
 */
class AppLockSession {
    private val mutableUnlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = mutableUnlocked.asStateFlow()

    // When the unlocked app went to the background.
    private var hiddenAtEpochMilliseconds: Long? = null
    private var lockEnabled = true

    // Until the settings were read, the strictest timeout applies.
    private var timeout = AppLockTimeout.IMMEDIATELY

    fun updateSettings(
        enabled: Boolean,
        timeout: AppLockTimeout
    ) {
        lockEnabled = enabled
        this.timeout = timeout
    }

    fun unlock() {
        hiddenAtEpochMilliseconds = null
        mutableUnlocked.value = true
    }

    /** Locks at once, whatever the timeout: the app's screen was closed (swiped away) while the process lives on. */
    fun lock() {
        hiddenAtEpochMilliseconds = null
        mutableUnlocked.value = false
    }

    fun hidden(atEpochMilliseconds: Long) {
        if (unlocked.value) hiddenAtEpochMilliseconds = atEpochMilliseconds
    }

    /** Locks right away when the app was hidden for at least the timeout; decided before anything is shown. */
    fun visible(nowEpochMilliseconds: Long) {
        val hiddenAt = hiddenAtEpochMilliseconds ?: return
        hiddenAtEpochMilliseconds = null
        if (lockEnabled && timeout.hasExpired(hiddenAt, nowEpochMilliseconds)) mutableUnlocked.value = false
    }
}
