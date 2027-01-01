package com.cbgm.sparrow.feature.conversationorchestration.lifecycle.runtime

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.invite.domain.model.InvitationPayloadType
import com.cbgm.sparrow.feature.invite.domain.usecase.MarkInvitationTransportFailedUseCase
import com.cbgm.sparrow.protocol.codec.PacketCodec
import com.cbgm.sparrow.protocol.packet.ContactInvitePacket
import com.cbgm.sparrow.protocol.packet.GroupInvitePacket

/** The application interprets failed packets; Messaging only manages transport state. */
class InvitationTransportFailureHandler(
    private val packetCodec: PacketCodec,
    private val markInvitationTransportFailed: MarkInvitationTransportFailedUseCase
) {
    suspend fun onFailed(encodedPacket: ByteArray): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            when (
                val packet = packetCodec.decode(encodedPacket)
                    .onFailure { failure ->
                        SparrowLog.error("InvitationTransportFailureHandler", "Could not decode failed invitation packet", failure)
                    }
                    .getOrNull()
            ) {
                is ContactInvitePacket ->
                    markInvitationTransportFailed(
                        payloadType = InvitationPayloadType.DIRECT,
                        invitationId = packet.invitationId
                    ).getOrThrow()

                is GroupInvitePacket ->
                    markInvitationTransportFailed(
                        payloadType = InvitationPayloadType.GROUP,
                        invitationId = packet.invitationId
                    ).getOrThrow()

                else -> Unit
            }
        }
}
