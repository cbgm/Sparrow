package com.cbgm.sparrow.feature.messaging.domain.port

import com.cbgm.sparrow.feature.messaging.domain.model.OutgoingWireAcceptance
import com.cbgm.sparrow.feature.messaging.domain.model.ProtocolOutboxItem

fun interface OutboxItemSender {
    suspend fun send(item: ProtocolOutboxItem): Result<OutgoingWireAcceptance>
}
