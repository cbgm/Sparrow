package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository

/** Tries every pending mailbox revocation again; returns how many succeeded. */
class RetryPendingMailboxRevocationsUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(): Result<Int> = repository.retryPendingRevocations()
}
