package com.cbgm.sparrow.feature.applock.data.repository

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.applock.data.datasource.AppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.domain.repository.AppDataWipeRepository

internal class AppDataWipeRepositoryImpl(
    private val dataSource: AppDataWipeDataSource
) : AppDataWipeRepository {
    private val logger = SparrowLog.withTag("AppDataWipe")

    override suspend fun wipe(): Result<Unit> =
        safeSuspendCall { dataSource.wipe() }
            .onFailure { error -> logger.error(error) { "Could not wipe app data" } }
}
