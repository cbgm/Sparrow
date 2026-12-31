package com.cbgm.sparrow.feature.backup.device

/** Starts the app again from its launch screen: Android in a fresh process, iOS reloads inside the running app. */
interface AppRestarter {
    fun restart()
}
