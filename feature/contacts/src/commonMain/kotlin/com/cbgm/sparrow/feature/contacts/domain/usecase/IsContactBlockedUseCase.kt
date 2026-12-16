package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.repository.ContactBlocklistRepository

/** Whether the user blocked this contact. */
class IsContactBlockedUseCase(
    private val repository: ContactBlocklistRepository
) {
    suspend operator fun invoke(contactId: String): Result<Boolean> = repository.isBlocked(contactId)
}
