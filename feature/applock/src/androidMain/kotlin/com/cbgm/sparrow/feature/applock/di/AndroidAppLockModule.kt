package com.cbgm.sparrow.feature.applock.di

import com.cbgm.sparrow.feature.applock.data.datasource.AppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockSettingsCipher
import com.cbgm.sparrow.feature.applock.device.AndroidAppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.device.AndroidAppLockSettingsCipher
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

actual val platformAppLockModule =
    module {
        single<AppLockSettingsCipher> { AndroidAppLockSettingsCipher() }
        single<AppDataWipeDataSource> {
            AndroidAppDataWipeDataSource(context = androidContext(), appLockSettingsCipher = get(), databaseKey = get())
        }
    }
