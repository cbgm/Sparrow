package com.cbgm.sparrow.feature.notification.device

/**
 * iOS has no background connection service (Android: the connection mode and its worker): Sparrow connects while it
 * runs, so there is nothing to start. Notification permission is asked during onboarding, as on Android.
 */
class IosNotificationRuntime : PlatformNotificationRuntime {
    override fun initialize() = Unit
}
