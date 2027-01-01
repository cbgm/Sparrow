package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneDirectorySyncDataSource
import com.cbgm.sparrow.feature.messaging.domain.repository.ControlPlaneDirectoryRepository

internal class ControlPlaneDirectoryRepositoryImpl(
    private val controlPlaneDirectorySyncDataSource: ControlPlaneDirectorySyncDataSource
) : ControlPlaneDirectoryRepository {
    override suspend fun restoreCached(): Result<Int> = controlPlaneDirectorySyncDataSource.restoreCached()

    override suspend fun refresh(): Result<Int> = controlPlaneDirectorySyncDataSource.refresh()

    override suspend fun synchronizeFrom(url: String): Result<Int> = controlPlaneDirectorySyncDataSource.synchronizeFrom(url)

    override suspend fun importJsonDirectory(url: String): Result<Int> = controlPlaneDirectorySyncDataSource.importJsonDirectory(url)

    override suspend fun forgetDirectoryTrustOnUserRemoval(): Result<Unit> = controlPlaneDirectorySyncDataSource.forgetDirectoryTrustOnUserRemoval()
}
