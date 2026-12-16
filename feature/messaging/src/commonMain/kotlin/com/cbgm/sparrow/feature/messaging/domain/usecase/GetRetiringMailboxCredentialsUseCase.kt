package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential

/** Mailbox credentials replaced by a renewal that stay readable until they expire. */
class GetRetiringMailboxCredentialsUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(): Result<List<LocalMailboxCredential>> =
        repository.allRetiring()
}
