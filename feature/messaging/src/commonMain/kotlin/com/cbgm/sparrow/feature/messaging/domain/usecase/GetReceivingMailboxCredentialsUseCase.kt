package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository

/** Every mailbox that still receives: the current ones and retiring ones a renewal replaced, unless being revoked. */
class GetReceivingMailboxCredentialsUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(): Result<List<LocalMailboxCredential>> =
        safeSuspendCall(logFailure = false) {
            (repository.allLocal().getOrThrow() + repository.allRetiring().getOrThrow())
                .filterNot(LocalMailboxCredential::revocationPending)
        }
}
