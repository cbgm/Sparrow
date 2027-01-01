package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRepository

class WaitForMailboxEnvelopesUseCase(
    private val repository: MailboxRepository
) {
    suspend operator fun invoke(
        accessEndpoint: String,
        credentials: List<LocalMailboxCredential>
    ): Result<Set<String>> =
        repository.ready(accessEndpoint = accessEndpoint, credentials = credentials)
}
