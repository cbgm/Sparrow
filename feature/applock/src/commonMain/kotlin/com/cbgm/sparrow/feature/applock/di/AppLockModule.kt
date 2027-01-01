package com.cbgm.sparrow.feature.applock.di

import com.cbgm.sparrow.data.datastore.DeviceBoundPreferenceKeys
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockPatternHashDataSource
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockSettingsLocalDataSource
import com.cbgm.sparrow.feature.applock.data.datasource.Argon2idAppLockPatternHashDataSource
import com.cbgm.sparrow.feature.applock.data.repository.AppDataWipeRepositoryImpl
import com.cbgm.sparrow.feature.applock.data.repository.AppLockRepositoryImpl
import com.cbgm.sparrow.feature.applock.data.repository.StoredFileRepositoryImpl
import com.cbgm.sparrow.feature.applock.domain.model.AppLockSession
import com.cbgm.sparrow.feature.applock.domain.repository.AppDataWipeRepository
import com.cbgm.sparrow.feature.applock.domain.repository.AppLockRepository
import com.cbgm.sparrow.feature.applock.domain.repository.StoredFileRepository
import com.cbgm.sparrow.feature.applock.domain.usecase.EncryptStoredFilesUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.KeepAppLockSettingsCurrentUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.LockAppUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.ObserveAppLockConfigurationUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.ObserveAppLockEnabledUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.ObserveAppLockIntegrityUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.ObserveAppLockRequiredUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.RecordAppHiddenUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.RecordAppVisibleUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.RemoveAppLockUnlockPatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.RemoveAppLockWipePatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.SaveAppLockUnlockPatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.SaveAppLockWipePatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.SetAppLockTimeoutUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.SetAppLockWipeAfterFailedAttemptsUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.TakeReplacedDeviceLockNoticeUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.UnlockAppUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.UnlockWithPatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.VerifyAppLockPatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.WipeAppDataUseCase
import com.cbgm.sparrow.feature.applock.presentation.AppLockViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

val appLockModule =
    module {
        single {
            AppLockSettingsLocalDataSource(dataStore = get(), appLockSettingsCipherDataSource = get())
        } bind DeviceBoundPreferenceKeys::class

        single<AppLockPatternHashDataSource> { Argon2idAppLockPatternHashDataSource() }

        single<AppLockRepository> {
            AppLockRepositoryImpl(
                appLockSettingsLocalDataSource = get(),
                appLockPatternHashDataSource = get(),
                secureRandomGenerator = get(),
                databaseKey = get()
            )
        }

        single<AppDataWipeRepository> { AppDataWipeRepositoryImpl(dataSource = get()) }

        single<StoredFileRepository> { StoredFileRepositoryImpl(encryption = get()) }

        factory { EncryptStoredFilesUseCase(repository = get()) }

        single { AppLockSession() }

        factory { ObserveAppLockRequiredUseCase(repository = get(), session = get()) }

        factory { ObserveAppLockEnabledUseCase(repository = get()) }

        factory { ObserveAppLockConfigurationUseCase(repository = get()) }

        factory { SetAppLockTimeoutUseCase(repository = get()) }

        factory { SetAppLockWipeAfterFailedAttemptsUseCase(repository = get()) }

        factory { SaveAppLockUnlockPatternUseCase(repository = get()) }

        factory { SaveAppLockWipePatternUseCase(repository = get()) }

        factory { RemoveAppLockUnlockPatternUseCase(repository = get()) }

        factory { RemoveAppLockWipePatternUseCase(repository = get()) }

        factory { VerifyAppLockPatternUseCase(repository = get()) }

        factory { UnlockWithPatternUseCase(repository = get(), unlockApp = get()) }

        factory { ObserveAppLockIntegrityUseCase(repository = get()) }

        factory { WipeAppDataUseCase(repository = get()) }

        factory { TakeReplacedDeviceLockNoticeUseCase(repository = get()) }

        factory { UnlockAppUseCase(session = get()) }

        factory { LockAppUseCase(session = get()) }

        factory { RecordAppHiddenUseCase(session = get()) }

        factory { KeepAppLockSettingsCurrentUseCase(repository = get(), session = get()) }

        factory { RecordAppVisibleUseCase(session = get()) }

        viewModel {
            AppLockViewModel(
                observeAppLockRequired = get(),
                observeAppLockIntegrity = get(),
                unlockWithPattern = get(),
                unlockApp = get(),
                wipeAppData = get()
            )
        }
    }
