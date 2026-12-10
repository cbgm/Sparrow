package com.cbgm.sparrow.runtime.startup.task

import com.cbgm.sparrow.presentation.model.AppInitializationDependencies
import com.cbgm.sparrow.runtime.startup.StartupTask
import com.cbgm.sparrow.runtime.startup.StartupTaskResult

class StartNotificationDispatcherStartupTask(
    private val initialization: AppInitializationDependencies
) : StartupTask {
    override val name = "notification dispatcher"
    override val waitForCompletion = false

    override suspend fun run(): StartupTaskResult {
        initialization.notificationDispatcher.start()
        return StartupTaskResult.Completed
    }
}
