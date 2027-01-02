package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.ProtocolOutboxItem
import com.cbgm.sparrow.feature.messaging.domain.repository.ProtocolOutbox

class FindProtocolOutboxItemUseCase(
    private val protocolOutbox: ProtocolOutbox
) {
    suspend operator fun invoke(packetId: String): Result<ProtocolOutboxItem?> = protocolOutbox.findByPacketId(packetId)
}
