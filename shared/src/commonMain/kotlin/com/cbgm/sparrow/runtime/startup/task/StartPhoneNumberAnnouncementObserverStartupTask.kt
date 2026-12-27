package com.cbgm.sparrow.runtime.startup.task

import com.cbgm.sparrow.presentation.model.AppInitializationDependencies

class StartPhoneNumberAnnouncementObserverStartupTask(
    initialization: AppInitializationDependencies
) : IdentityReadyStartupTask(initialization) {
    override val name = "phone number announcement observer"

    override suspend fun runAfterIdentityReady() {
        initialization.phoneNumberAnnouncementObserver.run()
    }
}
