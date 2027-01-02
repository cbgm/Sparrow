package com.cbgm.sparrow.feature.notification.device

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.messaging.domain.usecase.HoldConnectionKeepAliveUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ReleaseConnectionKeepAliveUseCase
import com.cbgm.sparrow.feature.notification.domain.port.HeadlessStartPort
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

/**
 * "Check now and then" on iOS, the counterpart of Android's ConnectionCheckWorker: run when iOS wakes Sparrow for a
 * background refresh (iosApp/iosApp/SparrowAppDelegate.swift). It connects long enough to build the circuits and fetch
 * what waits in the mailboxes (new messages show as notifications), then lets go before iOS's time is up.
 */
class IosConnectionCheck(
    private val holdConnectionKeepAlive: HoldConnectionKeepAliveUseCase,
    private val releaseConnectionKeepAlive: ReleaseConnectionKeepAliveUseCase,
    private val headlessStartPort: HeadlessStartPort,
    private val checkMilliseconds: Long = CHECK_MILLISECONDS
) {
    private val logger = SparrowLog.withTag("IosConnectionCheck")

    suspend fun run() {
        holdConnectionKeepAlive()
        try {
            // The App Lock can keep the start waiting; the check ends on time anyway.
            withTimeoutOrNull(checkMilliseconds.milliseconds) {
                headlessStartPort.start()
                delay(checkMilliseconds.milliseconds)
            }
            logger.info { "Checked for messages while Sparrow is closed" }
        } finally {
            releaseConnectionKeepAlive()
        }
    }

    private companion object {
        // iOS gives a background refresh about 30 seconds.
        const val CHECK_MILLISECONDS = 25_000L
    }
}
