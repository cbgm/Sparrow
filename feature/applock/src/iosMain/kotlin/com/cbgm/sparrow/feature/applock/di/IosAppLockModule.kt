package com.cbgm.sparrow.feature.applock.di

import com.cbgm.sparrow.feature.applock.data.datasource.AppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockSettingsCipher
import com.cbgm.sparrow.feature.applock.device.IosAppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.device.IosAppLockSettingsCipher
import org.koin.dsl.module

actual val platformAppLockModule =
    module {
        single<AppLockSettingsCipher> { IosAppLockSettingsCipher() }
        single<AppDataWipeDataSource> { IosAppDataWipeDataSource(appLockSettingsCipher = get()) }
    }
