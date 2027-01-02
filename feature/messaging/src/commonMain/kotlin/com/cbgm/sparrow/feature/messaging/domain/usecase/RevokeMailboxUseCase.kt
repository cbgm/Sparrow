package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRepository

class RevokeMailboxUseCase(
    private val repository: MailboxRepository
) {
    suspend operator fun invoke(credential: LocalMailboxCredential): Result<Unit> =
        repository.revoke(credential)
}
