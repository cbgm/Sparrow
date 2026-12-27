package com.cbgm.sparrow.data.database.identity

import com.cbgm.sparrow.data.database.SparrowDatabase

/** Deletes every row of every table. Room's clearAllTables exists on Android only. */
internal expect suspend fun SparrowDatabase.clearAllData()
