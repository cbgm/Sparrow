package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.repository.ContactBlocklistRepository

/** The contacts the user blocked. */
class GetBlockedContactIdsUseCase(
    private val repository: ContactBlocklistRepository
) {
    suspend operator fun invoke(): Result<Set<String>> = repository.getBlockedContactIds()
}
