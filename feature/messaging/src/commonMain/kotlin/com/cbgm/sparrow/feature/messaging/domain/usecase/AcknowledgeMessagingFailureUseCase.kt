package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.ProtocolOutbox

class AcknowledgeMessagingFailureUseCase(
    private val protocolOutbox: ProtocolOutbox
) {
    suspend operator fun invoke(eventId: String): Result<Unit> = protocolOutbox.acknowledgeFailure(eventId)
}
