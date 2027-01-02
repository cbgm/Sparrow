package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.PendingGroupPacketRepository

class DeletePendingGroupPacketUseCase(
    private val pendingGroupPacketRepository: PendingGroupPacketRepository
) {
    suspend operator fun invoke(packetId: String): Result<Unit> = pendingGroupPacketRepository.delete(packetId)
}
