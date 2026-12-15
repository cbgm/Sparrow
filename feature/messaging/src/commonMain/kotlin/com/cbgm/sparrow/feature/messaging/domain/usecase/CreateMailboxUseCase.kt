package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRepository
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential

class CreateMailboxUseCase(
    private val repository: MailboxRepository
) {
    suspend operator fun invoke(
        contactId: String,
        nodeId: String,
        routeEndpoint: String,
        accessEndpoint: String,
        sequence: Long,
        expiresAtEpochMilliseconds: Long
    ): Result<LocalMailboxCredential> =
        repository.create(
            contactId = contactId,
            nodeId = nodeId,
            routeEndpoint = routeEndpoint,
            accessEndpoint = accessEndpoint,
            sequence = sequence,
            expiresAtEpochMilliseconds = expiresAtEpochMilliseconds
        )
}
