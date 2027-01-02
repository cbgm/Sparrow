package com.cbgm.sparrow.feature.applock.data.datasource

/** Erases everything the app stores on this device; fails when the platform refuses. */
internal interface AppDataWipeDataSource {
    suspend fun wipe()
}
