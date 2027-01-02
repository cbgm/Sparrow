package com.cbgm.sparrow.runtime.startup.task

import com.cbgm.sparrow.presentation.model.AppInitializationDependencies

class StartPendingGroupPacketForwarderStartupTask(
    initialization: AppInitializationDependencies
) : IdentityReadyStartupTask(initialization) {
    override val name = "pending group packet forwarder"

    override suspend fun runAfterIdentityReady() {
        initialization.pendingGroupPacketForwarder.run()
    }
}
