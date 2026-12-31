package com.cbgm.sparrow.device

import com.cbgm.sparrow.di.stopIosDependencyInjection
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

// How the iOS app builds its screens anew (ContentView.swift registers it).
private var rebuildScreens: (() -> Unit)? = null

/** Called once by the iOS app with what builds the Compose screens anew; [reloadApp] uses it. */
fun setScreenRebuild(rebuild: () -> Unit) {
    rebuildScreens = rebuild
}

/**
 * Starts Sparrow anew inside the running app, as Android starts a new process after a restore: the app's services and
 * the database close, then the screens are built again, which starts the services and opens the (restored) database.
 */
internal fun reloadApp() {
    dispatch_async(dispatch_get_main_queue()) {
        stopIosDependencyInjection()
        rebuildScreens?.invoke()
    }
}
