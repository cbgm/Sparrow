package com.cbgm.sparrow.device

import com.cbgm.sparrow.di.initializeIosDependencyInjection
import com.cbgm.sparrow.feature.notification.device.IosConnectionCheck
import org.koin.mp.KoinPlatform

/**
 * Called by the iOS app's background refresh (SparrowAppDelegate.swift). iOS may wake the app without showing it, so
 * dependency injection is started here too; then Sparrow checks its mailboxes for about 25 seconds.
 */
@Throws(Exception::class)
suspend fun checkForMessagesInBackground(phoneSignIn: FirebasePhoneSignIn, textEmbedding: OnDeviceTextEmbedding) {
    initializeIosDependencyInjection(phoneSignIn.asPhoneAuthBridge(), textEmbedding.asTextEmbeddingEngine())
    KoinPlatform.getKoin().get<IosConnectionCheck>().run()
}
