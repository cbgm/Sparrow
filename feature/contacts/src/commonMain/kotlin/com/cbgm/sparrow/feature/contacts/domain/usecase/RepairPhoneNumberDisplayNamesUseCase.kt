package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.repository.ContactMergeRepository

// TODO: Remove two releases after 1.0.0 (see RepairPhoneNumberDisplayNamesStartupTask).
class RepairPhoneNumberDisplayNamesUseCase(
    private val repository: ContactMergeRepository
) {
    suspend operator fun invoke(): Result<Int> =
        repository.repairPhoneNumberDisplayNames()
}
