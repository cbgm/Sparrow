package com.cbgm.sparrow.feature.backup.di

import com.cbgm.sparrow.data.database.backup.IosLocalDataSnapshot
import com.cbgm.sparrow.data.database.backup.LocalDataSnapshot
import com.cbgm.sparrow.feature.backup.data.datasource.BackupDocumentDataSource
import com.cbgm.sparrow.feature.backup.device.AppRestarter
import com.cbgm.sparrow.feature.backup.device.IdentityOnlyBackupCodec
import com.cbgm.sparrow.feature.backup.device.IosAppRestarter
import com.cbgm.sparrow.feature.backup.device.IosBackupDocumentDataSource
import com.cbgm.sparrow.feature.backup.device.IosIdentityOnlyBackupCodec
import org.koin.dsl.module

val iosBackupModule =
    module {
        single<IdentityOnlyBackupCodec> { IosIdentityOnlyBackupCodec() }
        single<AppRestarter> { IosAppRestarter() }
        single<BackupDocumentDataSource> { IosBackupDocumentDataSource() }
        single<LocalDataSnapshot> { IosLocalDataSnapshot() }
    }
