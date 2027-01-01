package com.cbgm.sparrow.data.database.device

import androidx.room.Room
import androidx.room.RoomDatabase
import com.cbgm.sparrow.core.util.device.applicationSupportPath
import com.cbgm.sparrow.data.database.SparrowDatabase
import com.cbgm.sparrow.data.database.util.DatabaseConstants

/** The database file, in the app's Application Support folder. */
internal fun iosDatabasePath(): String = "${applicationSupportPath()}/${DatabaseConstants.DATABASE_NAME}"

/** The iOS Room builder for the database at [iosDatabasePath]. */
internal fun createIosDatabaseBuilder(): RoomDatabase.Builder<SparrowDatabase> =
    Room.databaseBuilder<SparrowDatabase>(name = iosDatabasePath())
