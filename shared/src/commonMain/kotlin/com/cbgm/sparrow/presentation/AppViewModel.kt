package com.cbgm.sparrow.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.logging.StartupTrace
import com.cbgm.sparrow.feature.applock.domain.usecase.KeepAppLockSettingsCurrentUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.LockAppUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.ObserveAppLockEnabledUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.RecordAppHiddenUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.RecordAppVisibleUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.TakeReplacedDeviceLockNoticeUseCase
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_applock_replaced_device_lock
import com.cbgm.sparrow.runtime.foreground.ForegroundRuntime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

class AppViewModel(
    private val foregroundRuntime: ForegroundRuntime,
    private val recordAppHidden: RecordAppHiddenUseCase,
    private val recordAppVisible: RecordAppVisibleUseCase,
    observeAppLockEnabled: ObserveAppLockEnabledUseCase,
    private val takeReplacedDeviceLockNotice: TakeReplacedDeviceLockNoticeUseCase,
    private val lockApp: LockAppUseCase,
    keepAppLockSettingsCurrent: KeepAppLockSettingsCurrentUseCase
) : ViewModel() {
    private val logger = SparrowLog.withTag("AppViewModel")

    /** While the app lock is on, the app's content must not show up in the recent-apps preview. */
    val appLockEnabled: Flow<Boolean> = observeAppLockEnabled()

    init {
        StartupTrace.begin()
        notifyReplacedDeviceLock()
        viewModelScope.launch {
            try {
                keepAppLockSettingsCurrent()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                logger.warn(error) { "App lock settings could not be followed; the last known timeout applies" }
            }
        }
    }

    // The lock of older versions used the device unlock; it cannot be carried over to a pattern, so say it is off.
    private fun notifyReplacedDeviceLock() {
        viewModelScope.launch {
            takeReplacedDeviceLockNotice()
                .onSuccess { replaced -> if (replaced) SparrowLog.hint(getString(Res.string.feature_applock_replaced_device_lock)) }
                .onFailure { error -> logger.warn(error) { "Could not check the replaced app lock" } }
        }
    }

    fun onAppVisible() {
        recordAppVisible()
        foregroundRuntime.onAppVisible()
    }

    fun onAppHidden() {
        recordAppHidden()
        foregroundRuntime.onAppHidden()
    }

    // Cleared when the app's screen is closed for good (swiped away, back from the last screen), not on rotation. The
    // connection service keeps the process, so without this the chats would show again without the lock.
    override fun onCleared() {
        lockApp()
    }
}
