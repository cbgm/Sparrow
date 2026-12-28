package com.cbgm.sparrow.feature.notification.device

import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNUserNotificationCenter

/**
 * iOS has no background connection service (Android: the connection mode and its worker): Sparrow connects while it
 * runs. At start it asks once for permission to show notifications; iOS remembers the answer.
 */
class IosNotificationRuntime : PlatformNotificationRuntime {
    override fun initialize() {
        UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
            UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
        ) { _, _ -> }
    }
}
