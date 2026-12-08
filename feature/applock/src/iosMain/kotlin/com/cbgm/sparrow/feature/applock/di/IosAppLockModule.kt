package com.cbgm.sparrow.feature.applock.di

import com.cbgm.sparrow.data.database.security.DatabaseKeyProtection
import com.cbgm.sparrow.data.database.security.IosDatabaseKeyProtection
import com.cbgm.sparrow.feature.applock.data.datasource.AppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.data.datasource.IosAppDataWipeDataSource
import com.cbgm.sparrow.feature.applock.data.storage.AppLockSettingsCipher
import com.cbgm.sparrow.feature.applock.data.storage.IosAppLockSettingsCipher
import org.koin.dsl.module

actual val platformAppLockModule =
    module {
        single<AppLockSettingsCipher> { IosAppLockSettingsCipher() }
        single<DatabaseKeyProtection> { IosDatabaseKeyProtection() }
        single<AppDataWipeDataSource> { IosAppDataWipeDataSource(cipher = get()) }
    }
