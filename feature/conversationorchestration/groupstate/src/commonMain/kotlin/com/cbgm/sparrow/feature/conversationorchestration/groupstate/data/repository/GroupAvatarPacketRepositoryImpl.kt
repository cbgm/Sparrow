package com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.repository

import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatarState
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.mapper.toGroupAvatarMetadata
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupAdminContext
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupAvatarPacketRepository
import com.cbgm.sparrow.protocol.packet.GroupAvatarUpdatedPacket
import com.cbgm.sparrow.protocol.packet.GroupProtocolPayloadEncoder

internal class GroupAvatarPacketRepositoryImpl(
    private val signatureCrypto: DetachedSignatureCrypto,
    private val payloadEncoder: GroupProtocolPayloadEncoder
) : GroupAvatarPacketRepository {
    override suspend fun create(state: GroupAvatarState, context: GroupAdminContext): Result<GroupAvatarUpdatedPacket> =
        safeSuspendCall {
            val unsigned =
                GroupAvatarUpdatedPacket(
                    packetId = IdGenerator.generate(prefix = "group-avatar"),
                    groupId = state.groupId,
                    epoch = context.epoch,
                    avatar = state.toGroupAvatarMetadata(),
                    adminSigningPublicKey = context.signingKeyPair.publicKey.copyOf(),
                    adminSignature = UNSIGNED_PACKET_MARKER
                )
            val signature =
                signatureCrypto
                    .sign(
                        payload = payloadEncoder.encodeAvatarUpdated(unsigned),
                        signingPrivateKey = context.signingKeyPair.privateKey
                    ).getOrThrow()
            unsigned.copy(adminSignature = signature)
        }

    override suspend fun verify(packet: GroupAvatarUpdatedPacket): Result<Unit> =
        signatureCrypto.verify(
            payload = payloadEncoder.encodeAvatarUpdated(packet),
            signature = packet.adminSignature,
            signingPublicKey = packet.adminSigningPublicKey
        )

    private companion object {
        val UNSIGNED_PACKET_MARKER = byteArrayOf(0)
    }
}
