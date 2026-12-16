package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.RoutingIdRepository

class GetLocalRoutingIdUseCase(
    private val repository: RoutingIdRepository
) {
    suspend operator fun invoke(): Result<String> =
        repository.getLocalRoutingId()
}
