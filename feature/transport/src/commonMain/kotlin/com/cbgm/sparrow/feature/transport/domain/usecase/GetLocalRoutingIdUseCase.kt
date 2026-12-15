package com.cbgm.sparrow.feature.transport.domain.usecase

import com.cbgm.sparrow.feature.transport.domain.repository.RoutingIdRepository

class GetLocalRoutingIdUseCase(
    private val repository: RoutingIdRepository
) {
    suspend operator fun invoke(): Result<String> =
        repository.getLocalRoutingId()
}
