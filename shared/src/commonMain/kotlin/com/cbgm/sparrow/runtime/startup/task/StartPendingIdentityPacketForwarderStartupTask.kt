package com.cbgm.sparrow.runtime.startup.task

import com.cbgm.sparrow.presentation.model.AppInitializationDependencies

class StartPendingIdentityPacketForwarderStartupTask(
    initialization: AppInitializationDependencies
) : IdentityReadyStartupTask(initialization) {
    override val name = "pending identity packet forwarder"

    override suspend fun runAfterIdentityReady() {
        initialization.pendingIdentityPacketForwarder.run()
    }
}
