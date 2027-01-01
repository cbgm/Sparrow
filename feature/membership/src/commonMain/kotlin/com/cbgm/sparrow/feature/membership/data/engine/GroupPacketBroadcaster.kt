package com.cbgm.sparrow.feature.membership.data.engine

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase
import com.cbgm.sparrow.protocol.codec.invoke
import com.cbgm.sparrow.protocol.packet.SparrowPacket

internal class GroupPacketBroadcaster(
    private val enqueueProtocolPacket: EnqueueProtocolPacketUseCase
) {
    suspend fun enqueueAll(packetsByContactId: Map<String, SparrowPacket>): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val failures = mutableListOf<String>()
            packetsByContactId.forEach { (contactId, packet) ->
                enqueueProtocolPacket(contactId, packet)
                    .onFailure { error ->
                        SparrowLog.error("GroupPacketBroadcaster", "Could not queue group packet for $contactId", error)
                        failures += "$contactId: ${error.message ?: error::class.simpleName.orEmpty()}"
                    }
            }
            check(failures.isEmpty()) {
                "Could not queue group packets for ${failures.joinToString()}"
            }
        }
}
