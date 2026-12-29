package com.cbgm.sparrow

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.window.ComposeUIViewController
import com.cbgm.sparrow.device.FirebasePhoneSignIn
import com.cbgm.sparrow.device.OnDeviceTextEmbedding
import com.cbgm.sparrow.device.asPhoneAuthBridge
import com.cbgm.sparrow.device.asTextEmbeddingEngine
import com.cbgm.sparrow.di.initializeIosDependencyInjection
import com.cbgm.sparrow.presentation.App
import platform.UIKit.UIViewController

/**
 * Called by the iOS app (ContentView.swift) with its Firebase phone sign-in (FirebasePhoneSignIn.swift) and MediaPipe
 * text embedder (MediaPipeTextEmbedding.swift); dependency injection starts before the first screen.
 */
fun MainViewController(phoneSignIn: FirebasePhoneSignIn, textEmbedding: OnDeviceTextEmbedding): UIViewController {
    initializeIosDependencyInjection(phoneSignIn.asPhoneAuthBridge(), textEmbedding.asTextEmbeddingEngine())
    return ComposeUIViewController {
        // iOS keyboards have no key to close them and iPhones no back button: a tap outside a text field closes it.
        val focusManager = LocalFocusManager.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(focusManager) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
        ) {
            App()
        }
    }
}
