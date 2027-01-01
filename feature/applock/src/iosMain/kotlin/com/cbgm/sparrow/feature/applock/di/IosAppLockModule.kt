package com.cbgm.sparrow.feature.applock.di

import com.cbgm.sparrow.feature.applock.data.datasource.AppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockSettingsCipherDataSource
import com.cbgm.sparrow.feature.applock.device.IosAppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.device.IosAppLockSettingsCipherDataSource
import org.koin.dsl.module

actual val platformAppLockModule =
    module {
        single<AppLockSettingsCipherDataSource> { IosAppLockSettingsCipherDataSource() }
        single<AppDataWipeDataSource> { IosAppDataWipeDataSource(appLockSettingsCipherDataSource = get()) }
    }
