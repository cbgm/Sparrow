package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneDirectorySynchronizer
import com.cbgm.sparrow.feature.messaging.domain.repository.ControlPlaneDirectoryRepository

internal class ControlPlaneDirectoryRepositoryImpl(
    private val controlPlaneDirectorySynchronizer: ControlPlaneDirectorySynchronizer
) : ControlPlaneDirectoryRepository {
    override suspend fun restoreCached(): Result<Int> = controlPlaneDirectorySynchronizer.restoreCached()

    override suspend fun refresh(): Result<Int> = controlPlaneDirectorySynchronizer.refresh()

    override suspend fun synchronizeFrom(url: String): Result<Int> = controlPlaneDirectorySynchronizer.synchronizeFrom(url)

    override suspend fun importJsonDirectory(url: String): Result<Int> = controlPlaneDirectorySynchronizer.importJsonDirectory(url)

    override suspend fun forgetDirectoryTrustOnUserRemoval(): Result<Unit> = controlPlaneDirectorySynchronizer.forgetDirectoryTrustOnUserRemoval()
}
