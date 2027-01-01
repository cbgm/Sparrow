package com.cbgm.sparrow.feature.applock.device

import android.app.ActivityManager
import android.content.Context
import com.cbgm.sparrow.data.database.security.DatabaseKeyProtection
import com.cbgm.sparrow.feature.applock.data.datasource.AppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockSettingsCipherDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Destroys the database key first (the encrypted database is unreadable from that moment, even if its file survives on
 * the flash storage), then the App Lock key, then lets Android clear all of the app's data (databases, files,
 * settings, its Keystore keys), which also ends the process.
 */
internal class AndroidAppDataWipeDataSource(
    private val context: Context,
    private val appLockSettingsCipherDataSource: AppLockSettingsCipherDataSource,
    private val databaseKey: DatabaseKeyProtection
) : AppDataWipeDataSource {
    override suspend fun wipe() {
        withContext(Dispatchers.IO) {
            databaseKey.erase()
            appLockSettingsCipherDataSource.deleteKey()
            check(context.getSystemService(ActivityManager::class.java).clearApplicationUserData()) {
                "Android refused to clear the app data"
            }
        }
    }
}
