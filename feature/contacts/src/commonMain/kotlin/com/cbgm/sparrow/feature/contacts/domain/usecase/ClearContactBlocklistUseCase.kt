package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.repository.ContactBlocklistRepository

/** Removes all blocks and the "block unknown invitations" switch, for example when local data is cleared. */
class ClearContactBlocklistUseCase(
    private val repository: ContactBlocklistRepository
) {
    suspend operator fun invoke(): Result<Unit> = repository.clear()
}
