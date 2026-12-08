package com.cbgm.sparrow.runtime.startup.task

import com.cbgm.sparrow.presentation.model.AppInitializationDependencies

class EncryptStoredFilesStartupTask(
    initialization: AppInitializationDependencies
) : IdentityReadyStartupTask(initialization) {
    override val name = "stored file encryption"

    override suspend fun runAfterIdentityReady() {
        initialization.encryptStoredFiles().getOrThrow()
    }
}
