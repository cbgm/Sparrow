package com.cbgm.sparrow.feature.conversationorchestration.lifecycle.runtime

import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.FindProtocolOutboxItemUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ResendProtocolPacketUseCase
import com.cbgm.sparrow.protocol.codec.invoke

/**
 * Owns delivery of the existing signed revocation packet. It does not decide whether
 * an exchange or conversation may be revoked, and never modifies feature state.
 */
class DirectChatAuthorizationRevocationSender(
    private val protocol: DirectChatAuthorizationRevocationProtocol,
    private val enqueueProtocolPacket: EnqueueProtocolPacketUseCase,
    private val findProtocolOutboxItem: FindProtocolOutboxItemUseCase,
    private val resendProtocolPacket: ResendProtocolPacketUseCase
) {
    suspend fun enqueueOrResend(
        peerId: String,
        exchangeId: String,
        inviteChallenge: ByteArray,
        signingKeyPair: LocalSigningKeyPair
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            require(peerId.isNotBlank()) { "Peer ID must not be blank" }
            require(exchangeId.isNotBlank()) { "Exchange ID must not be blank" }
            val packet = protocol.createPacket(
                invitationId = exchangeId,
                inviteChallenge = inviteChallenge,
                revokedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
                signingKeyPair = signingKeyPair
            ).getOrThrow()
            // Keep the same durable outbox/resend semantics as the original Identity path.
            // A previously sent/failed packet is requeued instead of generating a second row.
            if (findProtocolOutboxItem(packet.packetId).getOrThrow() == null) {
                enqueueProtocolPacket(peerId, packet).getOrThrow()
            } else {
                resendProtocolPacket(packet.packetId).getOrThrow()
            }
        }
}
