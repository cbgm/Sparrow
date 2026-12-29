package com.cbgm.sparrow.feature.backup.device

import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_backup_restored_notification_text
import com.cbgm.sparrow.resources.feature_backup_restored_notification_title
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.system.exitProcess

/**
 * iOS can't start an app again by itself. This ends the process, so nothing keeps the old database open, and first
 * schedules a notification that opens Sparrow again with a tap (when notifications are allowed).
 */
internal class IosAppRestarter : AppRestarter {
    override fun restart() {
        val content = UNMutableNotificationContent()
        runBlocking {
            content.setTitle(getString(Res.string.feature_backup_restored_notification_title))
            content.setBody(getString(Res.string.feature_backup_restored_notification_text))
        }
        // A second later the app is gone, so iOS shows it instead of handing it to the running app.
        val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(NOTIFICATION_DELAY_SECONDS, repeats = false)
        val request = UNNotificationRequest.requestWithIdentifier(NOTIFICATION_ID, content, trigger = trigger)
        UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(request) { _ -> exitProcess(0) }
    }

    private companion object {
        const val NOTIFICATION_ID = "backup-restored"
        const val NOTIFICATION_DELAY_SECONDS = 1.0
    }
}
