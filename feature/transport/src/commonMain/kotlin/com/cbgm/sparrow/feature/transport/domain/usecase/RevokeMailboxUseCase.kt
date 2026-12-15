package com.cbgm.sparrow.feature.transport.domain.usecase

import com.cbgm.sparrow.feature.transport.domain.repository.MailboxRepository
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential

class RevokeMailboxUseCase(
    private val repository: MailboxRepository
) {
    suspend operator fun invoke(credential: LocalMailboxCredential): Result<Unit> =
        repository.revoke(credential)
}
