package com.cbgm.sparrow.feature.backup.di

import com.cbgm.sparrow.feature.backup.data.datasource.BackupDocumentDataSource
import com.cbgm.sparrow.feature.backup.device.AndroidAppRestarter
import com.cbgm.sparrow.feature.backup.device.AndroidBackupDocumentDataSource
import com.cbgm.sparrow.feature.backup.device.AndroidIdentityOnlyBackupCodec
import com.cbgm.sparrow.feature.backup.device.AppRestarter
import com.cbgm.sparrow.feature.backup.device.IdentityOnlyBackupCodec
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val androidBackupModule =
    module {
        single<IdentityOnlyBackupCodec> { AndroidIdentityOnlyBackupCodec() }
        single<AppRestarter> { AndroidAppRestarter(context = androidContext()) }
        single<BackupDocumentDataSource> { AndroidBackupDocumentDataSource(context = androidContext()) }
    }
