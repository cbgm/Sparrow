package com.cbgm.sparrow.runtime.startup.task

import com.cbgm.sparrow.feature.contacts.domain.usecase.RepairPhoneNumberDisplayNamesUseCase
import com.cbgm.sparrow.runtime.startup.StartupTask
import com.cbgm.sparrow.runtime.startup.StartupTaskResult

// TODO: Remove two releases after 1.0.0, together with RepairPhoneNumberDisplayNamesUseCase,
// ContactMergeRepository.repairPhoneNumberDisplayNames and ContactMaintenanceDataSource: by then every install has run it.
class RepairPhoneNumberDisplayNamesStartupTask(
    private val repair: RepairPhoneNumberDisplayNamesUseCase
) : StartupTask {
    override val name = "repair phone-number display names"
    override val waitForCompletion = true

    override suspend fun run(): StartupTaskResult {
        repair().getOrThrow()
        return StartupTaskResult.Completed
    }
}
