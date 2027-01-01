package com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.repository

import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupAdminContext
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupTitleState
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupTitlePacketRepository
import com.cbgm.sparrow.protocol.packet.GroupProtocolPayloadEncoder
import com.cbgm.sparrow.protocol.packet.GroupTitleUpdatedPacket

internal class GroupTitlePacketRepositoryImpl(
    private val signatureCrypto: DetachedSignatureCrypto,
    private val payloadEncoder: GroupProtocolPayloadEncoder
) : GroupTitlePacketRepository {
    override suspend fun create(state: GroupTitleState, context: GroupAdminContext): Result<GroupTitleUpdatedPacket> =
        safeSuspendCall {
            val unsigned =
                GroupTitleUpdatedPacket(
                    packetId = IdGenerator.generate(prefix = "group-title"),
                    groupId = state.groupId,
                    epoch = context.epoch,
                    title = state.title,
                    changedAtEpochMilliseconds = state.changedAtEpochMilliseconds,
                    adminSigningPublicKey = context.signingKeyPair.publicKey.copyOf(),
                    adminSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                signatureCrypto
                    .sign(
                        payload = payloadEncoder.encodeTitleUpdated(unsigned),
                        signingPrivateKey = context.signingKeyPair.privateKey
                    ).getOrThrow()
            unsigned.copy(adminSignature = signature)
        }

    override suspend fun verify(packet: GroupTitleUpdatedPacket): Result<Unit> =
        signatureCrypto.verify(
            payload = payloadEncoder.encodeTitleUpdated(packet),
            signature = packet.adminSignature,
            signingPublicKey = packet.adminSigningPublicKey
        )

    private companion object {
        val UNSIGNED_PACKET_MARKER = byteArrayOf(0)
    }
}
