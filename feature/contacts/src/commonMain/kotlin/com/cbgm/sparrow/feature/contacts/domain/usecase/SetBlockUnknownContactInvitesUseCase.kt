package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.repository.ContactBlocklistRepository

/** Turns blocking invitations from people who are not contacts on or off. */
class SetBlockUnknownContactInvitesUseCase(
    private val repository: ContactBlocklistRepository
) {
    suspend operator fun invoke(enabled: Boolean): Result<Unit> = repository.setBlockUnknownContactInvites(enabled)
}
