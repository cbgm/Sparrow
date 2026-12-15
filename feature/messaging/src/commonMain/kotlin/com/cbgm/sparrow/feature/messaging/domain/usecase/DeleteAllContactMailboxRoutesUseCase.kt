package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository

/** Forgets every contact's mailbox route. */
class DeleteAllContactMailboxRoutesUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(): Result<Unit> =
        repository.deleteAllRemote()
}
