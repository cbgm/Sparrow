package com.cbgm.sparrow.feature.settings.di

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.applock.domain.usecase.ObserveAppLockConfigurationUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.RemoveAppLockUnlockPatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.RemoveAppLockWipePatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.SaveAppLockUnlockPatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.SaveAppLockWipePatternUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.SetAppLockTimeoutUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.SetAppLockWipeAfterFailedAttemptsUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.VerifyAppLockPatternUseCase
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactBlocklistRepository
import com.cbgm.sparrow.feature.settings.data.datasource.DataStoreSettingsLocalDataSource
import com.cbgm.sparrow.feature.settings.data.datasource.DeveloperErrorLogStorageDataSource
import com.cbgm.sparrow.feature.settings.data.datasource.SettingsLocalDataSource
import com.cbgm.sparrow.feature.settings.data.repository.ContactBlocklistRepositoryImpl
import com.cbgm.sparrow.feature.settings.data.repository.DeveloperErrorLogRepositoryImpl
import com.cbgm.sparrow.feature.settings.data.repository.LicencesRepositoryImpl
import com.cbgm.sparrow.feature.settings.data.repository.SettingsRepositoryImpl
import com.cbgm.sparrow.feature.settings.domain.repository.DeveloperErrorLogRepository
import com.cbgm.sparrow.feature.settings.domain.repository.LicensesRepository
import com.cbgm.sparrow.feature.settings.domain.repository.SettingsRepository
import com.cbgm.sparrow.feature.settings.domain.usecase.ClearDeveloperErrorsUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.ClearLocalDataUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.GetAppLanguageUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.GetAppThemeModeUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.GetBuildInfoUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.GetDeveloperEnabledUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.GetLicensesUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.InitAppLanguageUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.InitAppThemeModeUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.ObserveBlockUnknownContactInvitesUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.ObserveBlockedContactIdsUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.ObserveControlPlaneSettingsContextUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.ObserveDeveloperErrorsUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.ObserveDirectIdentitySetupModeUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.ObserveLastBackupAtUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.ObserveSettingsDomainContextUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.SetAppLanguageUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.SetAppThemeModeUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.SetBlockUnknownContactInvitesUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.SetDeveloperEnabledUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.SetDirectIdentitySetupModeUseCase
import com.cbgm.sparrow.feature.settings.presentation.applock.AppLockSettingsViewModel
import com.cbgm.sparrow.feature.settings.presentation.developer.DeveloperMenuViewModel
import com.cbgm.sparrow.feature.settings.presentation.developer.nodes.DeveloperNodesViewModel
import com.cbgm.sparrow.feature.settings.presentation.disclaimer.DisclaimerViewModel
import com.cbgm.sparrow.feature.settings.presentation.errors.DeveloperErrorLogViewModel
import com.cbgm.sparrow.feature.settings.presentation.licenses.LicensesViewModel
import com.cbgm.sparrow.feature.settings.presentation.network.ControlPlaneSettingsViewModel
import com.cbgm.sparrow.feature.settings.presentation.network.circuit.CircuitHopsViewModel
import com.cbgm.sparrow.feature.settings.presentation.network.node.PreferredNodeViewModel
import com.cbgm.sparrow.feature.settings.presentation.overview.SettingsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val settingsModule =
    module {
        single<SettingsLocalDataSource> {
            DataStoreSettingsLocalDataSource(dataStore = get())
        }

        single(createdAtStart = true) {
            DeveloperErrorLogStorageDataSource(dataStore = get()).also(SparrowLog::installErrorSink)
        }

        single<DeveloperErrorLogRepository> {
            DeveloperErrorLogRepositoryImpl(dataSource = get())
        }

        single<SettingsRepository> {
            SettingsRepositoryImpl(
                buildInfoDataSource = get(),
                settingsDataSource = get(),
                systemLanguageDataSource = get(),
                backupStatus = get()
            )
        }

        single<ContactBlocklistRepository> {
            ContactBlocklistRepositoryImpl(settingsDataSource = get())
        }

        single<LicensesRepository> {
            LicencesRepositoryImpl()
        }

        factory {
            GetAppLanguageUseCase(settingsRepository = get())
        }

        factory {
            GetDeveloperEnabledUseCase(settingsRepository = get())
        }

        factory {
            GetBuildInfoUseCase(settingsRepository = get())
        }

        factory {
            SetAppLanguageUseCase(settingsRepository = get())
        }

        factory {
            InitAppLanguageUseCase(settingsRepository = get())
        }

        factory {
            GetAppThemeModeUseCase(settingsRepository = get())
        }

        factory {
            SetAppThemeModeUseCase(settingsRepository = get())
        }

        factory {
            InitAppThemeModeUseCase(settingsRepository = get())
        }

        factory {
            SetDeveloperEnabledUseCase(settingsRepository = get())
        }

        factory {
            ObserveDirectIdentitySetupModeUseCase(repository = get())
        }

        factory {
            SetDirectIdentitySetupModeUseCase(repository = get())
        }

        factory {
            ObserveBlockUnknownContactInvitesUseCase(repository = get())
        }

        factory {
            SetBlockUnknownContactInvitesUseCase(repository = get())
        }

        factory {
            ObserveBlockedContactIdsUseCase(repository = get())
        }
        factory { ObserveLastBackupAtUseCase(repository = get()) }

        factory {
            ObserveSettingsDomainContextUseCase(
                observeDirectIdentitySetupMode = get(),
                observeBlockUnknownContactInvites = get(),
                observeBlockedContactIds = get(),
                observeLastBackupAt = get(),
                observeLocalEmbeddingState = get(),
                observeSemanticSearchState = get(),
                observeMessageSafetyState = get()
            )
        }

        factory {
            ObserveControlPlaneSettingsContextUseCase(
                configuration = get(),
                statusStore = get()
            )
        }

        factory {
            ClearLocalDataUseCase(settingsRepository = get(), directIdentitySetupModeRepository = get())
        }

        factory {
            GetLicensesUseCase(repository = get())
        }

        factory {
            ObserveDeveloperErrorsUseCase(repository = get())
        }

        factory {
            ClearDeveloperErrorsUseCase(repository = get())
        }

        viewModel { DisclaimerViewModel() }

        viewModel {
            AppLockSettingsViewModel(
                observeAppLockConfiguration = get<ObserveAppLockConfigurationUseCase>(),
                setAppLockTimeout = get<SetAppLockTimeoutUseCase>(),
                setAppLockWipeAfterFailedAttempts = get<SetAppLockWipeAfterFailedAttemptsUseCase>(),
                saveUnlockPattern = get<SaveAppLockUnlockPatternUseCase>(),
                saveWipePattern = get<SaveAppLockWipePatternUseCase>(),
                removeUnlockPattern = get<RemoveAppLockUnlockPatternUseCase>(),
                removeWipePattern = get<RemoveAppLockWipePatternUseCase>(),
                verifyPattern = get<VerifyAppLockPatternUseCase>()
            )
        }

        viewModel {
            SettingsViewModel(
                setAppLanguageUseCase = get(),
                getAppLanguageUseCase = get(),
                setAppThemeModeUseCase = get(),
                getAppThemeModeUseCase = get(),
                getDeveloperEnabledUseCase = get(),
                getBuildInfoUseCase = get(),
                setDeveloperModeEnabledUseCase = get(),
                observeSettingsDomainContext = get(),
                setDirectIdentitySetupMode = get(),
                setBlockUnknownContactInvites = get(),
                setSemanticSearchEnabled = get(),
                setLocalEmbeddingFeatureEnabled = get(),
                observeVoiceTranscriptionEnabled = get(),
                setVoiceTranscriptionEnabled = get(),
                observeActiveAutoReply = get()
            )
        }

        viewModel {
            ControlPlaneSettingsViewModel(
                savedStateHandle = get(),
                observeControlPlaneSettingsContext = get(),
                refreshControlPlaneHealth = get(),
                addManualControlPlane = get(),
                removeManualControlPlane = get(),
                setControlPlaneDirectory = get(),
                clearControlPlaneList = get(),
                clearControlPlaneListCache = get(),
                refreshControlPlaneDirectory = get(),
                synchronizeControlPlaneDirectory = get(),
                importControlPlaneList = get(),
                forgetControlPlaneDirectoryTrust = get()
            )
        }

        viewModel {
            DeveloperMenuViewModel(
                clearLocalDataUseCase = get(),
                getBuildInfoUseCase = get(),
                observeDeveloperErrorsUseCase = get(),
                setDeveloperEnabledUseCase = get(),
                observeTransportDiagnostics = get(),
                refreshTransportDiagnostics = get(),
                discardIdentityKeyStoreKey = get()
            )
        }

        viewModel {
            DeveloperNodesViewModel(observeTransportDiagnostics = get(), refreshTransportDiagnostics = get())
        }

        viewModel {
            PreferredNodeViewModel(
                getGatewayNodes = get(),
                observePreferredNode = get(),
                setPreferredNode = get()
            )
        }

        viewModel {
            CircuitHopsViewModel(
                observeCircuitHopCount = get(),
                observeCircuitStatus = get(),
                observeCircuitFallback = get(),
                observeCircuitCount = get(),
                observeConnectionMode = get(),
                observeDecoyCount = get(),
                observeRouteProtection = get(),
                canConnectWhileClosed = get(),
                setCircuitHopCount = get(),
                setCircuitFallback = get(),
                setCircuitCount = get(),
                setConnectionMode = get(),
                setDecoyCount = get()
            )
        }

        viewModel {
            DeveloperErrorLogViewModel(
                observeDeveloperErrorsUseCase = get(),
                clearDeveloperErrorsUseCase = get()
            )
        }

        viewModel {
            LicensesViewModel(getLicenses = get())
        }
    }
