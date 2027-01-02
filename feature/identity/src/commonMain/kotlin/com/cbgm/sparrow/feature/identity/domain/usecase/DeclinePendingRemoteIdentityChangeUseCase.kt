package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.core.packet.PacketCodec
import com.cbgm.sparrow.core.packet.invitation.ContactInvitationDeclineProtocol
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.FindProtocolOutboxItemUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ResendProtocolPacketUseCase
import kotlinx.coroutines.flow.first

/** Decline the signed identity-change offer with the SAME signed reply as a normal
 * direct invitation, then discard this exact candidate without changing trusted keys
 * or local history. Legacy candidates with no original challenge are local-only. */
class DeclinePendingRemoteIdentityChangeUseCase(
    private val observePending: ObservePendingRemoteIdentityChangesUseCase,
    private val dismiss: DismissPendingRemoteIdentityChangeUseCase,
    private val getLocalSigningKeyPair: GetLocalSigningKeyPairUseCase,
    private val protocol: ContactInvitationDeclineProtocol,
    private val packetCodec: PacketCodec,
    private val enqueueProtocolPacket: EnqueueProtocolPacketUseCase,
    private val findProtocolOutboxItem: FindProtocolOutboxItemUseCase,
    private val resendProtocolPacket: ResendProtocolPacketUseCase
) {
    suspend operator fun invoke(
        peerId: String,
        invitationId: String
    ): Result<Unit> = safeSuspendCall(logFailure = false) {
        val candidate = observePending().first().firstOrNull {
            it.peerId == peerId && it.invitationId == invitationId
        } ?: return@safeSuspendCall
        val challenge = candidate.originalInviteChallenge
        if (challenge != null && candidate.expiresAtEpochMilliseconds > SystemClock.nowEpochMilliseconds()) {
            val packet = protocol.createPacket(
                exchangeId = candidate.invitationId,
                inviteChallenge = challenge,
                declinedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
                signingKeyPair = getLocalSigningKeyPair().getOrThrow()
            ).getOrThrow()
            if (findProtocolOutboxItem(packet.packetId).getOrThrow() == null) {
                enqueueProtocolPacket(peerId, packet.packetId, packetCodec.encode(packet).getOrThrow()).getOrThrow()
            } else {
                resendProtocolPacket(packet.packetId).getOrThrow()
            }
        }
        dismiss(peerId, invitationId).getOrThrow()
    }
}
