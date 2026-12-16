package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.repository.ContactBlocklistRepository
import kotlinx.coroutines.flow.Flow

/** Whether invitations from people who are not contacts are blocked, as it changes. */
class ObserveBlockUnknownContactInvitesUseCase(
    private val repository: ContactBlocklistRepository
) {
    operator fun invoke(): Flow<Boolean> = repository.observeBlockUnknownContactInvites()
}
