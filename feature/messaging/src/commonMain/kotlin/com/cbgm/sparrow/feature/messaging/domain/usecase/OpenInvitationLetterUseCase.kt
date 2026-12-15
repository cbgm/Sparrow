package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.FederatedEnvelope
import com.cbgm.sparrow.feature.messaging.domain.model.InvitationLetterContent
import com.cbgm.sparrow.feature.messaging.domain.repository.InvitationLetterRepository

class OpenInvitationLetterUseCase(
    private val repository: InvitationLetterRepository
) {
    suspend operator fun invoke(envelope: FederatedEnvelope): Result<InvitationLetterContent> =
        repository.open(envelope)
}
