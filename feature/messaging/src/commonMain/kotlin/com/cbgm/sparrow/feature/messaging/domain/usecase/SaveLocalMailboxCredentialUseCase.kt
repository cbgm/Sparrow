package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository

/** Stores this device's mailbox credential for a contact. */
class SaveLocalMailboxCredentialUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(credential: LocalMailboxCredential): Result<Unit> =
        repository.saveLocal(credential = credential)
}
