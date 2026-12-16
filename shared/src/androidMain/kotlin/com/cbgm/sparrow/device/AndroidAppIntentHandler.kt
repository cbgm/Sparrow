package com.cbgm.sparrow.device

import android.content.Intent
import android.os.Bundle
import com.cbgm.sparrow.di.androidApplicationKoin
import com.cbgm.sparrow.feature.notification.device.SparrowNotificationIntentHandler
import com.cbgm.sparrow.feature.share.device.AndroidShareIntentHandler

fun consumeAndroidAppIntent(intent: Intent?) {
    val koin = androidApplicationKoin()
    val handled =
        koin.get<SparrowNotificationIntentHandler>().handle(intent) ||
            koin.get<AndroidShareIntentHandler>().handle(intent)

    // A handled intent must not run again when the activity is recreated.
    if (handled) {
        intent?.action = null
        intent?.data = null
        intent?.replaceExtras(null as Bundle?)
        intent?.clipData = null
    }
}
