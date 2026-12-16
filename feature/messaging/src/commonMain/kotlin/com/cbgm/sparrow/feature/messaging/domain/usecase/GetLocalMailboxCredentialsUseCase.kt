package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential

/** Every mailbox credential this device holds for its contacts. */
class GetLocalMailboxCredentialsUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(): Result<List<LocalMailboxCredential>> =
        repository.allLocal()
}
