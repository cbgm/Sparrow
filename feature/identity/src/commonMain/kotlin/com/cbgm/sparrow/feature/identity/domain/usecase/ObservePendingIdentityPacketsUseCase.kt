package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.model.PendingIdentityPacket
import com.cbgm.sparrow.feature.identity.domain.repository.PendingIdentityPacketRepository
import kotlinx.coroutines.flow.Flow

class ObservePendingIdentityPacketsUseCase(
    private val pendingIdentityPacketRepository: PendingIdentityPacketRepository
) {
    operator fun invoke(): Flow<List<PendingIdentityPacket>> = pendingIdentityPacketRepository.observeAll()
}
