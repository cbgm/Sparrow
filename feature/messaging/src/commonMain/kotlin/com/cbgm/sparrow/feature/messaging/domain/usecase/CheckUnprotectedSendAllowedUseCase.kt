package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.port.DirectSendingPort

class CheckUnprotectedSendAllowedUseCase(
    private val directSendingPort: DirectSendingPort
) {
    suspend operator fun invoke() = directSendingPort.checkUnprotectedSendAllowed()
}
