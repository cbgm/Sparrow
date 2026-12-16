package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository

/** Revokes every mailbox and forgets every contact's route. */
class RevokeAllMailboxesUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(): Result<Unit> = repository.revokeAll()
}
