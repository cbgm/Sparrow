package com.cbgm.sparrow.feature.transport.domain.usecase

import com.cbgm.sparrow.feature.transport.domain.repository.InvitationMailboxRepository
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential

class GetReceivingInvitationMailboxesUseCase(
    private val repository: InvitationMailboxRepository
) {
    suspend operator fun invoke(): Result<List<LocalMailboxCredential>> =
        repository.receiving()
}
