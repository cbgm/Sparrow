package com.cbgm.sparrow

import androidx.compose.ui.window.ComposeUIViewController
import com.cbgm.sparrow.di.initializeIosDependencyInjection
import com.cbgm.sparrow.presentation.App
import platform.UIKit.UIViewController

/** Called by the iOS app (ContentView.swift); dependency injection starts before the first screen. */
fun MainViewController(): UIViewController {
    initializeIosDependencyInjection()
    return ComposeUIViewController { App() }
}
