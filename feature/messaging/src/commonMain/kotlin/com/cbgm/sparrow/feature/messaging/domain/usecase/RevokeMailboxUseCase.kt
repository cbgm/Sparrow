package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRepository
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential

class RevokeMailboxUseCase(
    private val repository: MailboxRepository
) {
    suspend operator fun invoke(credential: LocalMailboxCredential): Result<Unit> =
        repository.revoke(credential)
}
