package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupAvatarPacketRepository
import com.cbgm.sparrow.protocol.packet.GroupAvatarUpdatedPacket

class VerifyGroupAvatarPacketUseCase(
    private val groupAvatarPacketRepository: GroupAvatarPacketRepository
) {
    suspend operator fun invoke(packet: GroupAvatarUpdatedPacket): Result<Unit> = groupAvatarPacketRepository.verify(packet)
}
