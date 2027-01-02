package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.PendingGroupPacket
import com.cbgm.sparrow.feature.membership.domain.repository.PendingGroupPacketRepository
import kotlinx.coroutines.flow.Flow

class ObservePendingGroupPacketsUseCase(
    private val pendingGroupPacketRepository: PendingGroupPacketRepository
) {
    operator fun invoke(): Flow<List<PendingGroupPacket>> = pendingGroupPacketRepository.observeAll()
}
