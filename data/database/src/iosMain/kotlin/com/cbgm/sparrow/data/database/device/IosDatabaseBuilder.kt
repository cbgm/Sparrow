@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.cbgm.sparrow.data.database.device

import androidx.room.Room
import androidx.room.RoomDatabase
import com.cbgm.sparrow.data.database.SparrowDatabase
import com.cbgm.sparrow.data.database.util.DatabaseConstants
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

/** The iOS Room builder; the database file lives in the app's Application Support folder. */
internal fun createIosDatabaseBuilder(): RoomDatabase.Builder<SparrowDatabase> =
    Room.databaseBuilder<SparrowDatabase>(name = "${applicationSupportPath()}/${DatabaseConstants.DATABASE_NAME}")

private fun applicationSupportPath(): String {
    val directory = NSFileManager.defaultManager.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null
    )
    return requireNotNull(directory?.path) { "The Application Support folder is not available" }
}
