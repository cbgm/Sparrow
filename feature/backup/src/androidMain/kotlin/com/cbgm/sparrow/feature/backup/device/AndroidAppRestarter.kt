package com.cbgm.sparrow.feature.backup.device

import android.content.Context
import android.content.Intent
import kotlin.system.exitProcess

/** Opens the launch screen as a new task and ends this process, so nothing keeps the old database open. */
internal class AndroidAppRestarter(
    private val context: Context
) : AppRestarter {
    override fun restart() {
        val launch = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName)) {
            "Sparrow has no launch screen"
        }
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(launch)
        exitProcess(0)
    }
}
