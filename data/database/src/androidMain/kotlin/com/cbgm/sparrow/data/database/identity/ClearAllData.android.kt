package com.cbgm.sparrow.data.database.identity

import com.cbgm.sparrow.data.database.SparrowDatabase

internal actual suspend fun SparrowDatabase.clearAllData() {
    clearAllTables()
}
