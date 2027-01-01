package com.cbgm.sparrow.feature.backup.di

import com.cbgm.sparrow.feature.backup.data.datasource.BackupDocumentDataSource
import com.cbgm.sparrow.feature.backup.device.AppRestarter
import com.cbgm.sparrow.feature.backup.device.IdentityOnlyBackupCodec
import com.cbgm.sparrow.feature.backup.device.IosAppRestarter
import com.cbgm.sparrow.feature.backup.device.IosBackupDocumentDataSource
import com.cbgm.sparrow.feature.backup.device.IosIdentityOnlyBackupCodec
import org.koin.core.module.Module
import org.koin.dsl.module

/** [reloadApp] reloads Sparrow inside the running app after a restore (the shared module's AppReload.kt). */
fun iosBackupModule(reloadApp: () -> Unit): Module =
    module {
        single<IdentityOnlyBackupCodec> { IosIdentityOnlyBackupCodec() }
        single<AppRestarter> { IosAppRestarter(reload = reloadApp) }
        single<BackupDocumentDataSource> { IosBackupDocumentDataSource() }
    }
