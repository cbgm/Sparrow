package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository

/** Forgets a retiring mailbox credential. */
class DeleteRetiringMailboxCredentialUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(routeId: String): Result<Unit> =
        repository.deleteRetiring(routeId = routeId)
}
