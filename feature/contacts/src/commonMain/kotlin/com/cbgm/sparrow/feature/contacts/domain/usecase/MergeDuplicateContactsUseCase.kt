package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.model.ContactMerge
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactMergeRepository

class MergeDuplicateContactsUseCase(
    private val repository: ContactMergeRepository
) {
    suspend operator fun invoke(merge: ContactMerge): Result<Unit> =
        repository.applyMerge(merge)
}
