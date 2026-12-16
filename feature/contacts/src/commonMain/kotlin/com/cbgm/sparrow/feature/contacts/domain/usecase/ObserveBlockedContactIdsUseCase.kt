package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.repository.ContactBlocklistRepository
import kotlinx.coroutines.flow.Flow

/** The contacts the user blocked, as they change. */
class ObserveBlockedContactIdsUseCase(
    private val repository: ContactBlocklistRepository
) {
    operator fun invoke(): Flow<Set<String>> = repository.observeBlockedContactIds()
}
