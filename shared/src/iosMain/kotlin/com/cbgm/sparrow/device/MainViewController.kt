package com.cbgm.sparrow

import androidx.compose.ui.window.ComposeUIViewController
import com.cbgm.sparrow.device.FirebasePhoneSignIn
import com.cbgm.sparrow.device.asPhoneAuthBridge
import com.cbgm.sparrow.di.initializeIosDependencyInjection
import com.cbgm.sparrow.presentation.App
import platform.UIKit.UIViewController

/**
 * Called by the iOS app (ContentView.swift) with its Firebase phone sign-in (FirebasePhoneSignIn.swift); dependency
 * injection starts before the first screen.
 */
fun MainViewController(phoneSignIn: FirebasePhoneSignIn): UIViewController {
    initializeIosDependencyInjection(phoneSignIn.asPhoneAuthBridge())
    return ComposeUIViewController { App() }
}
