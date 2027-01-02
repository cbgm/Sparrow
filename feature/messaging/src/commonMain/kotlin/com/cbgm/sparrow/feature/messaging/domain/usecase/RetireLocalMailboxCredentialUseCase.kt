package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository

/** Keeps a credential as retiring and makes its replacement the contact's credential. */
class RetireLocalMailboxCredentialUseCase(
    private val repository: MailboxRouteRepository
) {
    suspend operator fun invoke(retiring: LocalMailboxCredential, replacement: LocalMailboxCredential): Result<Unit> =
        repository.retireLocal(retiring = retiring, replacement = replacement)
}
