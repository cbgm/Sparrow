package com.cbgm.sparrow.feature.applock.device

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun AppLockBackHandler() {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    BackHandler { activity?.moveTaskToBack(true) }
}

internal tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
