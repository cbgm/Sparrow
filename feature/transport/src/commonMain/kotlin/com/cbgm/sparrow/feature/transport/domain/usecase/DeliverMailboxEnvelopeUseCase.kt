package com.cbgm.sparrow.feature.transport.domain.usecase

import com.cbgm.sparrow.feature.transport.domain.model.FederatedEnvelope
import com.cbgm.sparrow.feature.transport.domain.repository.MailboxRepository

class DeliverMailboxEnvelopeUseCase(
    private val repository: MailboxRepository
) {
    suspend operator fun invoke(envelope: FederatedEnvelope): Result<Unit> =
        repository.deliver(envelope)
}
