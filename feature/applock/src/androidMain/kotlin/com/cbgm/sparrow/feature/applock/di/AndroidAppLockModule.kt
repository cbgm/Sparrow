package com.cbgm.sparrow.feature.applock.di

import com.cbgm.sparrow.feature.applock.data.datasource.AndroidAppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.data.datasource.AppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.data.storage.AndroidAppLockSettingsCipher
import com.cbgm.sparrow.feature.applock.data.storage.AppLockSettingsCipher
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

actual val platformAppLockModule =
    module {
        single<AppLockSettingsCipher> { AndroidAppLockSettingsCipher() }
        single<AppDataWipeDataSource> {
            AndroidAppDataWipeDataSource(context = androidContext(), cipher = get(), databaseKey = get())
        }
    }
