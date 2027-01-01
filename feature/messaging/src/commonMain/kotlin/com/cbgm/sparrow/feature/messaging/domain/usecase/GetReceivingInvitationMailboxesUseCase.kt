package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import com.cbgm.sparrow.feature.messaging.domain.repository.InvitationMailboxRepository

class GetReceivingInvitationMailboxesUseCase(
    private val repository: InvitationMailboxRepository
) {
    suspend operator fun invoke(): Result<List<LocalMailboxCredential>> =
        repository.receiving()
}
