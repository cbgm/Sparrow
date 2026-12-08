package com.cbgm.sparrow.feature.applock.data.datasource

import android.app.ActivityManager
import android.content.Context
import com.cbgm.sparrow.feature.applock.data.storage.AppLockSettingsCipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Deletes the App Lock key, then lets Android clear all of the app's data (databases, files, settings, its Keystore
 * keys), which also ends the process.
 */
internal class AndroidAppDataWipeDataSource(
    private val context: Context,
    private val cipher: AppLockSettingsCipher
) : AppDataWipeDataSource {
    override suspend fun wipe() {
        withContext(Dispatchers.IO) {
            cipher.deleteKey()
            check(context.getSystemService(ActivityManager::class.java).clearApplicationUserData()) {
                "Android refused to clear the app data"
            }
        }
    }
}
