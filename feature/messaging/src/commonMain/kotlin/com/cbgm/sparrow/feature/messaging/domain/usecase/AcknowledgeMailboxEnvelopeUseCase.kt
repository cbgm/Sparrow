package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRepository
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential

class AcknowledgeMailboxEnvelopeUseCase(
    private val repository: MailboxRepository
) {
    suspend operator fun invoke(credential: LocalMailboxCredential, envelopeId: String): Result<Unit> =
        repository.acknowledge(credential = credential, envelopeId = envelopeId)
}
