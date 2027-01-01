package com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.repository

import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupAdminContext
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupDescriptionState
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupDescriptionPacketRepository
import com.cbgm.sparrow.protocol.packet.GroupDescriptionUpdatedPacket
import com.cbgm.sparrow.protocol.packet.GroupProtocolPayloadEncoder

internal class GroupDescriptionPacketRepositoryImpl(
    private val signatureCrypto: DetachedSignatureCrypto,
    private val payloadEncoder: GroupProtocolPayloadEncoder
) : GroupDescriptionPacketRepository {
    override suspend fun create(state: GroupDescriptionState, context: GroupAdminContext): Result<GroupDescriptionUpdatedPacket> =
        safeSuspendCall {
            val unsigned =
                GroupDescriptionUpdatedPacket(
                    packetId = IdGenerator.generate(prefix = "group-description"),
                    groupId = state.groupId,
                    epoch = context.epoch,
                    description = state.description,
                    changedAtEpochMilliseconds = state.changedAtEpochMilliseconds,
                    adminSigningPublicKey = context.signingKeyPair.publicKey.copyOf(),
                    adminSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                signatureCrypto
                    .sign(
                        payload = payloadEncoder.encodeDescriptionUpdated(unsigned),
                        signingPrivateKey = context.signingKeyPair.privateKey
                    ).getOrThrow()
            unsigned.copy(adminSignature = signature)
        }

    override suspend fun verify(packet: GroupDescriptionUpdatedPacket): Result<Unit> =
        signatureCrypto.verify(
            payload = payloadEncoder.encodeDescriptionUpdated(packet),
            signature = packet.adminSignature,
            signingPublicKey = packet.adminSigningPublicKey
        )

    private companion object {
        val UNSIGNED_PACKET_MARKER = byteArrayOf(0)
    }
}
