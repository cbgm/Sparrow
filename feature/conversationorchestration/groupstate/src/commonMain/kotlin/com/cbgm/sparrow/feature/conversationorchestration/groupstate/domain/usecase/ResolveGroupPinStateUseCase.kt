package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupPinState
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupPinPacketRepository
import com.cbgm.sparrow.protocol.packet.GroupPinUpdatedPacket

class ResolveGroupPinStateUseCase(
    private val groupPinPacketRepository: GroupPinPacketRepository
) {
    operator fun invoke(
        packet: GroupPinUpdatedPacket,
        senderContactId: String?,
        isMine: Boolean,
        pinnedByContactId: String?,
        isPinnedByMe: Boolean
    ): GroupPinState =
        groupPinPacketRepository.toGroupPinState(packet, senderContactId, isMine, pinnedByContactId, isPinnedByMe)
}
