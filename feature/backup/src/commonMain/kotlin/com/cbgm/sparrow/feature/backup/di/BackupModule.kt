package com.cbgm.sparrow.feature.backup.di

import com.cbgm.sparrow.feature.backup.data.datasource.BackupPreferencesDataSource
import com.cbgm.sparrow.feature.backup.data.datasource.BackupRestoreDataSource
import com.cbgm.sparrow.feature.backup.data.datasource.BackupStatusDataSource
import com.cbgm.sparrow.feature.backup.data.repository.BackupRepositoryImpl
import com.cbgm.sparrow.feature.backup.domain.repository.BackupRepository
import com.cbgm.sparrow.feature.backup.domain.usecase.CreateBackupUseCase
import com.cbgm.sparrow.feature.backup.domain.usecase.LoadBackupOverviewUseCase
import com.cbgm.sparrow.feature.backup.domain.usecase.ObserveLastBackupUseCase
import com.cbgm.sparrow.feature.backup.domain.usecase.OpenBackupForRestoreUseCase
import com.cbgm.sparrow.feature.backup.domain.usecase.RestoreBackupDataUseCase
import com.cbgm.sparrow.feature.backup.presentation.BackupViewModel
import com.cbgm.sparrow.feature.backup.presentation.restore.BackupRestoreViewModel
import com.cbgm.sparrow.protocol.backup.BackupRestoreSource
import com.cbgm.sparrow.protocol.backup.BackupStatusSource
import com.cbgm.sparrow.protocol.backup.DeviceBoundPreferenceSource
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

val backupModule =
    module {
        single { BackupPreferencesDataSource(dataStore = get(), deviceBoundSources = getAll<DeviceBoundPreferenceSource>()) }
        singleOf(::BackupStatusDataSource) { bind<BackupStatusSource>() }
        single {
            BackupRestoreDataSource(
                documents = get(),
                cipher = get(),
                identityOnlyCodec = get(),
                snapshot = get(),
                preferences = get(),
                groupKeys = get()
            )
        } bind BackupRestoreSource::class
        single<BackupRepository> {
            BackupRepositoryImpl(
                snapshot = get(),
                preferences = get(),
                status = get(),
                documents = get(),
                encryptionKeys = get(),
                signingKeys = get(),
                groupKeys = get(),
                cipher = get(),
                restore = get(),
                restarter = get()
            )
        }

        factory { ObserveLastBackupUseCase(repository = get()) }
        factory { LoadBackupOverviewUseCase(repository = get()) }
        factory { CreateBackupUseCase(repository = get()) }
        factory { OpenBackupForRestoreUseCase(repository = get(), checkRestorableIdentity = get()) }
        factory { RestoreBackupDataUseCase(repository = get()) }

        viewModel {
            BackupViewModel(
                observeLastBackup = get(),
                loadBackupOverview = get(),
                createBackup = get()
            )
        }

        viewModel {
            BackupRestoreViewModel(
                normalizePhoneNumber = get(),
                openBackup = get(),
                saveRestoredIdentity = get(),
                restoreBackupData = get()
            )
        }
    }
