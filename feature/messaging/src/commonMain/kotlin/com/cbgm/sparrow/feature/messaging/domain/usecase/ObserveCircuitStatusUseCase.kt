package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.CircuitStatus
import com.cbgm.sparrow.feature.messaging.domain.port.CircuitPort
import kotlinx.coroutines.flow.StateFlow

/** Whether the circuit is up, through how many hops, and its last measured round trip. */
class ObserveCircuitStatusUseCase(
    private val circuitRunner: CircuitPort
) {
    operator fun invoke(): StateFlow<CircuitStatus> = circuitRunner.status
}
