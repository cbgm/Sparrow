package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.port.DirectSendingPort

class HasProtectingCircuitUseCase(
    private val directSendingPort: DirectSendingPort
) {
    operator fun invoke(): Boolean = directSendingPort.hasProtectingCircuit()
}
