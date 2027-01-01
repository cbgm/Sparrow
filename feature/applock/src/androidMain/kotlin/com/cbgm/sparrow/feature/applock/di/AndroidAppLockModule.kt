package com.cbgm.sparrow.feature.applock.di

import com.cbgm.sparrow.feature.applock.data.datasource.AppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockSettingsCipherDataSource
import com.cbgm.sparrow.feature.applock.device.AndroidAppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.device.AndroidAppLockSettingsCipherDataSource
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

actual val platformAppLockModule =
    module {
        single<AppLockSettingsCipherDataSource> { AndroidAppLockSettingsCipherDataSource() }
        single<AppDataWipeDataSource> {
            AndroidAppDataWipeDataSource(context = androidContext(), appLockSettingsCipherDataSource = get(), databaseKey = get())
        }
    }
