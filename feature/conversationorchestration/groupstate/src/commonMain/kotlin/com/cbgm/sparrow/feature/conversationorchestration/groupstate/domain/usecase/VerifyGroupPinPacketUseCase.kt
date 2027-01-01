package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupPinPacketRepository
import com.cbgm.sparrow.protocol.packet.GroupPinUpdatedPacket

class VerifyGroupPinPacketUseCase(
    private val groupPinPacketRepository: GroupPinPacketRepository
) {
    suspend operator fun invoke(packet: GroupPinUpdatedPacket): Result<Unit> = groupPinPacketRepository.verify(packet)
}
