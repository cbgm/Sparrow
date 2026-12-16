package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRepository
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential

class WaitForMailboxEnvelopesUseCase(
    private val repository: MailboxRepository
) {
    suspend operator fun invoke(
        accessEndpoint: String,
        credentials: List<LocalMailboxCredential>
    ): Result<Set<String>> =
        repository.ready(accessEndpoint = accessEndpoint, credentials = credentials)
}
