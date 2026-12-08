package com.cbgm.sparrow.runtime.startup.task

import com.cbgm.sparrow.presentation.model.AppInitializationDependencies

class DeleteUnusedComposerMediaStartupTask(
    initialization: AppInitializationDependencies
) : IdentityReadyStartupTask(initialization) {
    override val name = "unused composer media cleanup"

    override suspend fun runAfterIdentityReady() {
        initialization.deleteUnusedComposerMedia().getOrThrow()
    }
}
