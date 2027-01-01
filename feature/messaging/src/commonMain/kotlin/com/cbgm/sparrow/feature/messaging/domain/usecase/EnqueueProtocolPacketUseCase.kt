package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.ProtocolOutboxItem
import com.cbgm.sparrow.feature.messaging.domain.repository.ProtocolOutbox

class EnqueueProtocolPacketUseCase(
    private val protocolOutbox: ProtocolOutbox
) {
    suspend operator fun invoke(
        contactId: String,
        packetId: String,
        encodedPacket: ByteArray
    ): Result<ProtocolOutboxItem> = protocolOutbox.enqueue(contactId, packetId, encodedPacket)
}
