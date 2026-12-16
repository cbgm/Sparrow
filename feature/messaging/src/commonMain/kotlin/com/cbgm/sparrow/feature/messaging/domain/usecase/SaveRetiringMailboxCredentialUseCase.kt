package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential

/** Stores a retiring mailbox credential. */
class SaveRetiringMailboxCredentialUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(credential: LocalMailboxCredential): Result<Unit> =
        repository.saveRetiring(credential = credential)
}
