package com.cbgm.sparrow.feature.transport.domain.usecase

import com.cbgm.sparrow.feature.transport.domain.model.FederatedEnvelope
import com.cbgm.sparrow.feature.transport.domain.model.InvitationLetterContent
import com.cbgm.sparrow.feature.transport.domain.repository.InvitationLetterRepository

class OpenInvitationLetterUseCase(
    private val repository: InvitationLetterRepository
) {
    suspend operator fun invoke(envelope: FederatedEnvelope): Result<InvitationLetterContent> =
        repository.open(envelope)
}
