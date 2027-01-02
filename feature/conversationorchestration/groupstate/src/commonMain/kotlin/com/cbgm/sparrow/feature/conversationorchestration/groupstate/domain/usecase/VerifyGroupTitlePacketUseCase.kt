package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.packet.GroupTitleUpdatedPacket
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupTitlePacketRepository

class VerifyGroupTitlePacketUseCase(
    private val groupTitlePacketRepository: GroupTitlePacketRepository
) {
    suspend operator fun invoke(packet: GroupTitleUpdatedPacket): Result<Unit> = groupTitlePacketRepository.verify(packet)
}
