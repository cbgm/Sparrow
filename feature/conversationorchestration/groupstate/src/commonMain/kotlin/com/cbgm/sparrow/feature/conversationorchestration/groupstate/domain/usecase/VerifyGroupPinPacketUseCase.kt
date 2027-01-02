package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.packet.GroupPinUpdatedPacket
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupPinPacketRepository

class VerifyGroupPinPacketUseCase(
    private val groupPinPacketRepository: GroupPinPacketRepository
) {
    suspend operator fun invoke(packet: GroupPinUpdatedPacket): Result<Unit> = groupPinPacketRepository.verify(packet)
}
