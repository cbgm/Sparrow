package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.domain.repository.ProtocolOutbox
import com.cbgm.sparrow.protocol.codec.enqueue
import com.cbgm.sparrow.protocol.packet.SparrowPacket

internal class GroupPacketBroadcastDataSource(
    private val protocolOutbox: ProtocolOutbox
) {
    suspend fun enqueueAll(packetsByContactId: Map<String, SparrowPacket>): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val failures = mutableListOf<String>()
            packetsByContactId.forEach { (contactId, packet) ->
                protocolOutbox.enqueue(contactId, packet)
                    .onFailure { error ->
                        SparrowLog.error("GroupPacketBroadcastDataSource", "Could not queue group packet for $contactId", error)
                        failures += "$contactId: ${error.message ?: error::class.simpleName.orEmpty()}"
                    }
            }
            check(failures.isEmpty()) {
                "Could not queue group packets for ${failures.joinToString()}"
            }
        }
}
