package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactMergeRepository

class DeleteContactUseCase(
    private val repository: ContactMergeRepository
) {
    suspend operator fun invoke(
        contactId: String
    ): Result<Unit> = safeSuspendCall(logFailure = false) {
        repository.removePeerIdentity(contactId).getOrThrow()
    }
}
