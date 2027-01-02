package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.packet.GroupDescriptionUpdatedPacket
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupDescriptionPacketRepository

class VerifyGroupDescriptionPacketUseCase(
    private val groupDescriptionPacketRepository: GroupDescriptionPacketRepository
) {
    suspend operator fun invoke(packet: GroupDescriptionUpdatedPacket): Result<Unit> = groupDescriptionPacketRepository.verify(packet)
}
