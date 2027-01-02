package com.cbgm.sparrow.feature.notification.device

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.messaging.domain.usecase.HoldConnectionKeepAliveUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ReleaseConnectionKeepAliveUseCase
import com.cbgm.sparrow.feature.notification.domain.port.HeadlessStartPort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * Keeps Sparrow connected while the app is closed ("Always connected"): as long as it runs, the circuits, the mailbox
 * waits and the outbox keep running ([HoldConnectionKeepAliveUseCase]), so messages arrive at once without any push service.
 * Android only allows that with a visible notification. Started again by Android after it was stopped (sticky).
 */
class ConnectionService : Service() {
    private val logger = SparrowLog.withTag("ConnectionService")
    private val holdConnectionKeepAlive by inject<HoldConnectionKeepAliveUseCase>()
    private val releaseConnectionKeepAlive by inject<ReleaseConnectionKeepAliveUseCase>()
    private val headlessStartPort by inject<HeadlessStartPort>()
    private val notificationPresenter by inject<AndroidConversationNotificationPresenter>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        startInForeground()
        holdConnectionKeepAlive()
        // Started without the app (after a reboot), the runtime is not running yet.
        scope.launch {
            safeCall(logFailure = false) { headlessStartPort.start() }.onFailure { error -> logger.warn { "Sparrow could not start in the background: ${error.message}" } }
        }
        logger.info { "Connection kept while Sparrow is closed" }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        startInForeground()
        return START_STICKY
    }

    override fun onDestroy() {
        releaseConnectionKeepAlive()
        scope.cancel()
        logger.info { "Connection no longer kept while Sparrow is closed" }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startInForeground() {
        val notification = notificationPresenter.createConnectionNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(AndroidConversationNotificationPresenter.CONNECTION_NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(AndroidConversationNotificationPresenter.CONNECTION_NOTIFICATION_ID, notification)
        }
    }
}
