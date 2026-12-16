package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.repository.ContactBlocklistRepository

/** Whether invitations from people who are not contacts are blocked. */
class GetBlockUnknownContactInvitesUseCase(
    private val repository: ContactBlocklistRepository
) {
    suspend operator fun invoke(): Result<Boolean> = repository.getBlockUnknownContactInvites()
}
