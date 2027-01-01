package com.cbgm.sparrow.feature.notification.device

import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter

/** Shows a local notification now; one with the same [identifier] is replaced. */
internal fun showLocalNotification(
    identifier: String,
    title: String,
    body: String
) {
    val content = UNMutableNotificationContent().apply {
        setTitle(title)
        setBody(body)
        setSound(UNNotificationSound.defaultSound)
    }
    UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(
        UNNotificationRequest.requestWithIdentifier(identifier, content, trigger = null),
        withCompletionHandler = null
    )
}

internal fun cancelLocalNotification(identifier: String) {
    val center = UNUserNotificationCenter.currentNotificationCenter()
    center.removePendingNotificationRequestsWithIdentifiers(listOf(identifier))
    center.removeDeliveredNotificationsWithIdentifiers(listOf(identifier))
}
