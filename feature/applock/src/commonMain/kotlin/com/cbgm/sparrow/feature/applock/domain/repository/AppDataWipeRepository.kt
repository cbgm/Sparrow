package com.cbgm.sparrow.feature.applock.domain.repository

interface AppDataWipeRepository {
    /** Erases all app data on this device. On Android the process normally ends right away. */
    suspend fun wipe(): Result<Unit>
}
