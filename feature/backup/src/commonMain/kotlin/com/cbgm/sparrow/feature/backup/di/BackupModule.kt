package com.cbgm.sparrow.feature.backup.di

import com.cbgm.sparrow.data.datastore.DeviceBoundPreferenceKeys
import com.cbgm.sparrow.feature.backup.data.datasource.BackupPreferencesDataSource
import com.cbgm.sparrow.feature.backup.data.datasource.BackupRestoreDataSource
import com.cbgm.sparrow.feature.backup.data.datasource.BackupStatusDataSource
import com.cbgm.sparrow.feature.backup.data.repository.BackupRepositoryImpl
import com.cbgm.sparrow.feature.backup.domain.repository.BackupRepository
import com.cbgm.sparrow.feature.backup.domain.usecase.CreateBackupUseCase
import com.cbgm.sparrow.feature.backup.domain.usecase.CreateSharedBackupUseCase
import com.cbgm.sparrow.feature.backup.domain.usecase.LoadBackupOverviewUseCase
import com.cbgm.sparrow.feature.backup.domain.usecase.ObserveLastBackupUseCase
import com.cbgm.sparrow.feature.backup.domain.usecase.OpenBackupForRestoreUseCase
import com.cbgm.sparrow.feature.backup.domain.usecase.RepairIdentityFromBackupUseCase
import com.cbgm.sparrow.feature.backup.domain.usecase.RestoreBackupDataUseCase
import com.cbgm.sparrow.feature.backup.presentation.BackupViewModel
import com.cbgm.sparrow.feature.backup.presentation.repair.IdentityRepairViewModel
import com.cbgm.sparrow.feature.backup.presentation.restore.BackupRestoreViewModel
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val backupModule =
    module {
        single { BackupPreferencesDataSource(dataStore = get(), deviceBoundKeys = getAll<DeviceBoundPreferenceKeys>()) }
        singleOf(::BackupStatusDataSource)
        single {
            BackupRestoreDataSource(
                documents = get(),
                cipher = get(),
                identityOnlyCodec = get(),
                snapshot = get(),
                preferences = get()
            )
        }
        single<BackupRepository> {
            BackupRepositoryImpl(
                snapshot = get(),
                preferences = get(),
                status = get(),
                documents = get(),
                cipher = get(),
                restore = get(),
                restarter = get()
            )
        }

        factory { ObserveLastBackupUseCase(repository = get()) }
        factory { LoadBackupOverviewUseCase(repository = get()) }
        factory {
            CreateBackupUseCase(
                repository = get(),
                getLocalEncryptionKeyPair = get(),
                getLocalSigningKeyPair = get(),
                exportGroupKeys = get(),
                getLocalPhoneNumber = get(),
                getLocalIdentityName = get()
            )
        }
        factory { CreateSharedBackupUseCase(repository = get(), createBackup = get()) }
        factory { OpenBackupForRestoreUseCase(repository = get(), checkRestorableIdentity = get()) }
        factory {
            RestoreBackupDataUseCase(repository = get(), restoreGroupKeys = get(), awaitPhoneVerificationTokenUsed = get())
        }
        factory { RepairIdentityFromBackupUseCase(repository = get(), repairIdentityKeys = get()) }

        viewModel {
            IdentityRepairViewModel(
                repairIdentityFromBackup = get(),
                resetIdentity = get()
            )
        }

        viewModel {
            BackupViewModel(
                observeLastBackup = get(),
                loadBackupOverview = get(),
                createBackup = get(),
                createSharedBackup = get()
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
