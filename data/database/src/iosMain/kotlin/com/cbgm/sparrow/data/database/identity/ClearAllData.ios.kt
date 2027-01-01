package com.cbgm.sparrow.data.database.identity

import androidx.room.execSQL
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.cbgm.sparrow.data.database.SparrowDatabase

/**
 * What Room's clearAllTables does on Android: every table emptied in one transaction, foreign keys off meanwhile so
 * the order doesn't matter. Room's own bookkeeping table and SQLite's internal tables are kept.
 */
internal actual suspend fun SparrowDatabase.clearAllData() {
    useWriterConnection { connection ->
        val tableNames =
            connection.usePrepared(
                "SELECT name FROM sqlite_master WHERE type = 'table' " +
                    "AND name NOT LIKE 'sqlite_%' AND name <> 'room_master_table'"
            ) { statement ->
                buildList {
                    while (statement.step()) add(statement.getText(0))
                }
            }
        connection.execSQL("PRAGMA foreign_keys = OFF")
        try {
            connection.immediateTransaction {
                tableNames.forEach { tableName -> execSQL("DELETE FROM `$tableName`") }
            }
        } finally {
            connection.execSQL("PRAGMA foreign_keys = ON")
        }
    }
}
