package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.port.ConnectionKeepAlivePort

class HoldConnectionKeepAliveUseCase(
    private val connectionKeepAlivePort: ConnectionKeepAlivePort
) {
    operator fun invoke() = connectionKeepAlivePort.hold()
}
