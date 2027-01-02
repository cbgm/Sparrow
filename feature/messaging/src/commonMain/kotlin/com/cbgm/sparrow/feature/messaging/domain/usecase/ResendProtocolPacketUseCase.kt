package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.ProtocolOutbox

class ResendProtocolPacketUseCase(
    private val protocolOutbox: ProtocolOutbox
) {
    suspend operator fun invoke(packetId: String): Result<Unit> = protocolOutbox.resend(packetId)
}
