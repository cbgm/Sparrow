package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.PendingIdentityPacketRepository

class DeletePendingIdentityPacketUseCase(
    private val pendingIdentityPacketRepository: PendingIdentityPacketRepository
) {
    suspend operator fun invoke(packetId: String): Result<Unit> = pendingIdentityPacketRepository.delete(packetId)
}
