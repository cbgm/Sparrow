package com.cbgm.sparrow.data.database.device

import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteDriver
import com.cbgm.sparrow.data.database.SparrowDatabase
import com.cbgm.sparrow.data.database.migration.MessagePartPayloadMigration53To54
import kotlinx.coroutines.Dispatchers

/**
 * Applies database configuration shared by all platforms. The platform passes the [driver], which decides how the
 * file is opened (on Android: encrypted with SQLCipher).
 */
fun buildSparrowDatabase(builder: RoomDatabase.Builder<SparrowDatabase>, driver: SQLiteDriver): SparrowDatabase =
    builder
        .setDriver(driver)
        .setQueryCoroutineContext(Dispatchers.IO)
        .addMigrations(MessagePartPayloadMigration53To54)
        .build()
