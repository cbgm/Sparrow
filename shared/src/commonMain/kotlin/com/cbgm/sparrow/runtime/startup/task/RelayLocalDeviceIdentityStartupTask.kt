package com.cbgm.sparrow.runtime.startup.task

import com.cbgm.sparrow.presentation.model.AppInitializationDependencies
import com.cbgm.sparrow.runtime.startup.StartupTask
import com.cbgm.sparrow.runtime.startup.StartupTaskResult

/** The network waits for the device identity until this hands it over the first time, so it starts right away. */
class RelayLocalDeviceIdentityStartupTask(
    private val initialization: AppInitializationDependencies
) : StartupTask {
    override val name = "local device identity relay"
    override val waitForCompletion = false

    override suspend fun run(): StartupTaskResult {
        initialization.localDeviceIdentityRelay.run()
        return StartupTaskResult.Completed
    }
}
