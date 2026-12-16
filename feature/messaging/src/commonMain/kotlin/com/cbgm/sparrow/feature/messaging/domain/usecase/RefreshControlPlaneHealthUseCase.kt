package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.ControlPlaneStatusRepository

/** Asks every configured Control Plane whether it answers. */
class RefreshControlPlaneHealthUseCase(
    private val statusRepository: ControlPlaneStatusRepository
) {
    suspend operator fun invoke() = statusRepository.refreshHealth()
}
