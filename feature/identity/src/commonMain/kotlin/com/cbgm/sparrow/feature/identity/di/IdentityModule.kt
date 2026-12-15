package com.cbgm.sparrow.feature.identity.di

import com.cbgm.sparrow.core.util.phone.LocalPhoneNumberSource
import com.cbgm.sparrow.core.util.phone.PhoneNumberNormalizer
import com.cbgm.sparrow.feature.identity.crypto.IdentityAcknowledgementCrypto
import com.cbgm.sparrow.feature.identity.crypto.IdentityAcknowledgementPayloadEncoder
import com.cbgm.sparrow.feature.identity.crypto.IdentityKeyGenerator
import com.cbgm.sparrow.feature.identity.crypto.SodiumIdentityAcknowledgementCrypto
import com.cbgm.sparrow.feature.identity.crypto.SodiumIdentityKeyGenerator
import com.cbgm.sparrow.feature.identity.data.IdentityLocalResetHandler
import com.cbgm.sparrow.feature.identity.data.datasource.ApprovedIdentityReconnectionDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.DirectIdentitySetupModeLocalDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.IdentityExchangeDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.IdentityExchangeStoreDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.IdentityVerificationDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.LocalIdentityKeyDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.LocalIdentityProfileDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.LocalIdentitySharingDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.LocalProfilePictureDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.ManualIdentityExchangeDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.PendingRemoteIdentityChangeDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.PublicIdentityDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.RemoteIdentityDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.RemoteProfilePictureDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.SparrowDataStorePublicIdentityDataSource
import com.cbgm.sparrow.feature.identity.data.protocol.IdentityVerificationReceiptEncoder
import com.cbgm.sparrow.feature.identity.data.repository.ApprovedIdentityReconnectionRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.DirectIdentitySetupModeRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.IdentityExchangeRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.IdentityRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.IdentityShareRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.IdentityVerificationRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.LocalIdentityKeyRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.LocalIdentityProfileRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.LocalIdentitySharingRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.LocalProfilePictureRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.PendingRemoteIdentityChangeRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.PhoneNumberBindingRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.PhoneVerificationSlotRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.RemoteIdentityImportRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.RemoteIdentityReadRepositoryImpl
import com.cbgm.sparrow.feature.identity.data.repository.RemoteProfilePictureRepositoryImpl
import com.cbgm.sparrow.feature.identity.domain.repository.ApprovedIdentityReconnectionRepository
import com.cbgm.sparrow.feature.identity.domain.repository.DirectIdentitySetupModeRepository
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityExchangeRepository
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityRepository
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityShareRepository
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityVerificationRepository
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityKeyRepository
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityProfileRepository
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentitySharingRepository
import com.cbgm.sparrow.feature.identity.domain.repository.LocalProfilePictureRepository
import com.cbgm.sparrow.feature.identity.domain.repository.PendingRemoteIdentityChangeRepository
import com.cbgm.sparrow.feature.identity.domain.repository.PhoneNumberBindingRepository
import com.cbgm.sparrow.feature.identity.domain.repository.PhoneVerificationSlotRepository
import com.cbgm.sparrow.feature.identity.domain.repository.RemoteIdentityImportRepository
import com.cbgm.sparrow.feature.identity.domain.repository.RemoteIdentityReadRepository
import com.cbgm.sparrow.feature.identity.domain.repository.RemoteProfilePictureRepository
import com.cbgm.sparrow.feature.identity.domain.usecase.AcceptIdentityExchangeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.AcceptRemoteIdentityHandshakeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.AcknowledgeQueuedRecoveryInvitationUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ApplyPeerProfilePictureUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ApplyRemoteProfilePictureMetadataUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ApprovePendingRemoteIdentityChangeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.CancelIdentityExchangeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.CheckDirectPeerAuthorizedUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ClaimPhoneNumberUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.CloseIdentityExchangeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ConfirmPhoneVerificationCodeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.CreateIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.CreateSharedIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.DeclineIdentityExchangeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.DeclinePendingRemoteIdentityChangeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.DecodeSharedIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.DiscardIdentityKeyStoreKeyUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.DismissPendingRemoteIdentityChangeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.EncodeSharedIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.EnsureRemoteSigningIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.EstablishMutualIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.FindDirectAuthorizationBlockUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.FindRemoteIdentityPeerIdUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetApprovedIdentityReconnectionUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetDirectIdentitySetupModeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetIdentityExchangeBindingUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetIdentityExchangeClosureUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetIdentityPeerStateUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetIdentityStatusUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetInviteProfilePictureMetadataUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalEncryptionKeyPairUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalIdentityNameUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalPhoneNumberUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalPublicIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalSigningKeyPairUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalSigningPublicKeyUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetMessageProfilePictureMetadataUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetPublicIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetRemoteIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetTrustedGroupAuthorityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.HandleIdentityVerificationReceiptUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ImportRemoteIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.InvalidateIdentityExchangeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.LoadMutualMemberIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.NormalizeLocalPhoneNumberUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveApprovedIdentityReconnectionsUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveDirectIdentitySetupModeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveIdentityHandshakeStateUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveIdentityKeysUsableUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveIdentityResultsUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveLastBackupAtUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveLocalIdentityReadyUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveLocalIdentitySharedUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveLocalProfilePictureUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObservePendingRemoteIdentityChangesUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObservePhoneNumberBindingUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObservePhoneVerificationLimitReachedUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveRemoteIdentitiesUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ReassignIdentityExchangePeerUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ReceiveIdentityAcknowledgementUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ReceiveIdentityExchangeAcceptedUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ReceiveIdentityExchangeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ReceiveIdentityReadyUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ReceiveManualIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.RecordLocalIdentitySharedUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.RecordRemoteIdentityDeclineUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.RecoverIncompleteIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.RecoverManualIdentityExchangeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.RemoveLocalProfilePictureUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.RequireApprovedIdentityPinnedUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.RequireLocalPhoneNumberUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ReservePhoneVerificationSlotUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ResetDirectIdentitySetupModeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ResolveIdentityStatusUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.SaveLocalPhoneNameUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.SendIdentityVerificationReceiptUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.SendPhoneVerificationCodeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.SetDirectIdentitySetupModeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.SetLocalProfilePictureUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.StagePendingRemoteIdentityChangeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.StageRemoteIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.StartIdentityExchangeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.StartManualIdentityExchangeUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.VerifyRemoteIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.restore.CheckRestorableIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.restore.RepairIdentityFromBackupUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.restore.SaveRestoredIdentityUseCase
import com.cbgm.sparrow.feature.identity.presentation.create.IdentityCreateViewModel
import com.cbgm.sparrow.feature.identity.presentation.details.IdentityDetailsViewModel
import com.cbgm.sparrow.feature.identity.presentation.overview.IdentityOverviewViewModel
import com.cbgm.sparrow.feature.identity.presentation.repair.IdentityRepairViewModel
import com.cbgm.sparrow.feature.identity.presentation.share.ShareIdentityViewModel
import com.cbgm.sparrow.feature.identity.presentation.verification.PhoneVerificationViewModel
import com.cbgm.sparrow.protocol.identity.LocalEncryptionKeyPairSource
import com.cbgm.sparrow.protocol.identity.LocalIdentityChangeHandler
import com.cbgm.sparrow.protocol.identity.LocalPublicIdentitySource
import com.cbgm.sparrow.protocol.identity.LocalSigningKeyPairSource
import com.cbgm.sparrow.protocol.identity.LocalSigningPublicKeySource
import com.cbgm.sparrow.protocol.profile.LocalProfilePictureMetadataSource
import com.cbgm.sparrow.protocol.profile.LocalProfilePictureSource
import com.cbgm.sparrow.protocol.profile.RemoteProfilePictureMetadataProcessor
import com.cbgm.sparrow.protocol.profile.RemoteProfilePictureSource
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val identityModule =
    module {
        single { IdentityAcknowledgementPayloadEncoder() }
        single<IdentityAcknowledgementCrypto> {
            SodiumIdentityAcknowledgementCrypto(payloadEncoder = get())
        }
        single<IdentityKeyGenerator> { SodiumIdentityKeyGenerator() }
        single<LocalIdentityChangeHandler> {
            IdentityLocalResetHandler(
                mailboxCapabilityLifecycle = get(),
                localIdentityDataResetter = get()
            )
        }
        singleOf(::LocalIdentitySharingDataSource)
        singleOf(::LocalIdentitySharingRepositoryImpl) { bind<LocalIdentitySharingRepository>() }
        factory { ObserveLocalIdentitySharedUseCase(repository = get()) }
        factory { RecordLocalIdentitySharedUseCase(repository = get()) }
        singleOf(::IdentityExchangeStoreDataSource)
        singleOf(::DirectIdentitySetupModeLocalDataSource)
        singleOf(::DirectIdentitySetupModeRepositoryImpl) { bind<DirectIdentitySetupModeRepository>() }
        singleOf(::IdentityExchangeDataSource)
        singleOf(::ManualIdentityExchangeDataSource)
        singleOf(::IdentityExchangeRepositoryImpl) { bind<IdentityExchangeRepository>() }
        singleOf(::RemoteIdentityDataSource)
        singleOf(::ApprovedIdentityReconnectionDataSource)
        singleOf(::ApprovedIdentityReconnectionRepositoryImpl) { bind<ApprovedIdentityReconnectionRepository>() }
        factory { ObserveApprovedIdentityReconnectionsUseCase(repository = get()) }
        factory { GetApprovedIdentityReconnectionUseCase(repository = get()) }
        factory { AcknowledgeQueuedRecoveryInvitationUseCase(repository = get()) }
        singleOf(::PendingRemoteIdentityChangeDataSource)
        singleOf(::PendingRemoteIdentityChangeRepositoryImpl) { bind<PendingRemoteIdentityChangeRepository>() }
        factory { StagePendingRemoteIdentityChangeUseCase(repository = get()) }
        factory { ObservePendingRemoteIdentityChangesUseCase(repository = get()) }
        factory { DismissPendingRemoteIdentityChangeUseCase(repository = get()) }
        factory { DeclinePendingRemoteIdentityChangeUseCase(get(), get(), get(), get(), get()) }
        factory { ApprovePendingRemoteIdentityChangeUseCase(repository = get()) }
        singleOf(::RemoteIdentityReadRepositoryImpl) { bind<RemoteIdentityReadRepository>() }
        factory { GetRemoteIdentityUseCase(repository = get()) }
        factory { FindRemoteIdentityPeerIdUseCase(repository = get()) }
        factory { ObserveRemoteIdentitiesUseCase(repository = get()) }
        single<RemoteIdentityImportRepository> {
            RemoteIdentityImportRepositoryImpl(remoteIdentityDao = get(), mailboxCapabilityLifecycle = get())
        }
        factory { ImportRemoteIdentityUseCase(repository = get()) }
        singleOf(::IdentityVerificationReceiptEncoder)
        singleOf(::IdentityVerificationDataSource)
        singleOf(::IdentityVerificationRepositoryImpl) { bind<IdentityVerificationRepository>() }
        factory { VerifyRemoteIdentityUseCase(repository = get()) }
        factory { SendIdentityVerificationReceiptUseCase(repository = get()) }
        factory { HandleIdentityVerificationReceiptUseCase(contactVerificationRepository = get()) }

        factory { StartIdentityExchangeUseCase(repository = get()) }
        factory { StartManualIdentityExchangeUseCase(repository = get()) }
        factory {
            RecoverManualIdentityExchangeUseCase(
                setupModeRepository = get(),
                getRemoteIdentity = get(),
                startManualIdentityExchange = get()
            )
        }
        factory { AcceptIdentityExchangeUseCase(repository = get()) }
        factory { DeclineIdentityExchangeUseCase(repository = get()) }
        factory { ObserveIdentityResultsUseCase(repository = get()) }
        factory { CancelIdentityExchangeUseCase(repository = get()) }
        factory { GetIdentityPeerStateUseCase(repository = get(), pendingRemoteIdentityChanges = get()) }
        factory { GetIdentityExchangeBindingUseCase(repository = get()) }
        factory { InvalidateIdentityExchangeUseCase(repository = get()) }
        factory { GetIdentityExchangeClosureUseCase(repository = get()) }
        factory { CloseIdentityExchangeUseCase(repository = get()) }
        factory { ReceiveIdentityExchangeUseCase(repository = get()) }
        factory { ReceiveManualIdentityUseCase(repository = get()) }
        factory { ReceiveIdentityAcknowledgementUseCase(repository = get()) }
        factory { ReassignIdentityExchangePeerUseCase(repository = get()) }
        factory { ReceiveIdentityExchangeAcceptedUseCase(repository = get()) }
        factory { RecordRemoteIdentityDeclineUseCase(repository = get()) }
        factory { ReceiveIdentityReadyUseCase(repository = get()) }
        factory { StageRemoteIdentityUseCase(repository = get()) }
        factory { AcceptRemoteIdentityHandshakeUseCase(repository = get()) }
        factory { EstablishMutualIdentityUseCase(repository = get()) }
        factory { EnsureRemoteSigningIdentityUseCase(repository = get()) }
        factory { ApplyRemoteProfilePictureMetadataUseCase(processor = get()) }

        single<PublicIdentityDataSource> {
            SparrowDataStorePublicIdentityDataSource(dataStore = get())
        }

        single {
            LocalIdentityProfileDataSource(
                dataStore = get(),
                phoneNumberNormalizer = get()
            )
        }

        single<LocalPhoneNumberSource> {
            get<LocalIdentityProfileDataSource>()
        }

        // PhoneVerificationRepository is bound by the platform module (Firebase on Android).
        factory {
            SendPhoneVerificationCodeUseCase(
                repository = get(),
                localIdentityProfileRepository = get()
            )
        }
        factory {
            ConfirmPhoneVerificationCodeUseCase(
                repository = get(),
                localIdentityProfileRepository = get<LocalIdentityProfileRepository>()
            )
        }
        single<PhoneVerificationSlotRepository> {
            PhoneVerificationSlotRepositoryImpl(slotSource = get(), profileDataSource = get())
        }
        factory { ReservePhoneVerificationSlotUseCase(repository = get()) }
        single<PhoneNumberBindingRepository> { PhoneNumberBindingRepositoryImpl(bindingSource = get()) }
        factory { ObservePhoneNumberBindingUseCase(repository = get()) }
        factory { ClaimPhoneNumberUseCase(repository = get()) }
        viewModel {
            PhoneVerificationViewModel(
                reserveSlot = get(),
                sendCode = get(),
                confirmCode = get()
            )
        }

        single {
            LocalProfilePictureDataSource(
                dataStore = get(),
                fileDataSource = get()
            )
        }

        single {
            RemoteProfilePictureDataSource(
                profilePictureDao = get(),
                fileDataSource = get(),
                cryptoHash = get()
            )
        }

        single<LocalIdentityProfileRepository> {
            LocalIdentityProfileRepositoryImpl(dataSource = get())
        }

        single<LocalProfilePictureRepository> {
            LocalProfilePictureRepositoryImpl(dataSource = get())
        }

        single<RemoteProfilePictureRepository> {
            RemoteProfilePictureRepositoryImpl(dataSource = get())
        }

        single<LocalProfilePictureMetadataSource> { get<LocalProfilePictureDataSource>() }
        single<LocalProfilePictureSource> { get<LocalProfilePictureDataSource>() }
        single<RemoteProfilePictureMetadataProcessor> { get<RemoteProfilePictureDataSource>() }
        single<RemoteProfilePictureSource> { get<RemoteProfilePictureDataSource>() }

        single { LocalIdentityKeyDataSource(privateKeyStorage = get(), publicIdentityDataSource = get()) }

        single<IdentityRepository> {
            IdentityRepositoryImpl(
                identityKeyGenerator = get(),
                signatureCrypto = get(),
                transportCipher = get(),
                privateKeyStorage = get(),
                publicIdentityDataSource = get(),
                backupStatus = get(),
                backupRestore = get(),
                keyDataSource = get<LocalIdentityKeyDataSource>()
            )
        }
        single<LocalSigningKeyPairSource> { get<LocalIdentityKeyDataSource>() }
        single<LocalPublicIdentitySource> { get<LocalIdentityKeyDataSource>() }
        single<LocalEncryptionKeyPairSource> { get<LocalIdentityKeyDataSource>() }
        single<LocalSigningPublicKeySource> { get<LocalIdentityKeyDataSource>() }
        single<LocalIdentityKeyRepository> { LocalIdentityKeyRepositoryImpl(keyDataSource = get()) }
        factory { GetLocalPublicIdentityUseCase(repository = get()) }
        factory { GetLocalSigningKeyPairUseCase(repository = get()) }
        factory { GetLocalEncryptionKeyPairUseCase(repository = get()) }
        factory { GetLocalSigningPublicKeyUseCase(repository = get()) }
        factory { RequireLocalPhoneNumberUseCase(repository = get()) }
        factory { GetInviteProfilePictureMetadataUseCase(repository = get()) }
        factory { GetMessageProfilePictureMetadataUseCase(repository = get()) }

        single {
            CreateIdentityUseCase(repository = get<IdentityRepository>())
        }

        single {
            GetIdentityStatusUseCase(repository = get<IdentityRepository>())
        }

        single {
            RecoverIncompleteIdentityUseCase(
                identityRepository = get<IdentityRepository>(),
                localIdentityChangeHandler = get()
            )
        }

        single {
            ResolveIdentityStatusUseCase(
                identityRepository = get<IdentityRepository>(),
                localIdentityChangeHandler = get(),
                recoverIncompleteIdentity = get()
            )
        }

        single {
            ObserveIdentityKeysUsableUseCase(identityRepository = get<IdentityRepository>())
        }

        single {
            DiscardIdentityKeyStoreKeyUseCase(identityRepository = get<IdentityRepository>())
        }

        single {
            RepairIdentityFromBackupUseCase(identityRepository = get<IdentityRepository>())
        }

        single {
            GetPublicIdentityUseCase(repository = get<IdentityRepository>())
        }

        single {
            GetLocalPhoneNumberUseCase(localIdentityProfileRepository = get<LocalIdentityProfileRepository>())
        }
        factory {
            ObservePhoneVerificationLimitReachedUseCase(localIdentityProfileRepository = get<LocalIdentityProfileRepository>())
        }

        factory {
            ObserveLocalProfilePictureUseCase(repository = get<LocalProfilePictureRepository>())
        }

        factory {
            SetLocalProfilePictureUseCase(repository = get<LocalProfilePictureRepository>())
        }

        factory {
            RemoveLocalProfilePictureUseCase(repository = get<LocalProfilePictureRepository>())
        }

        factory {
            ObserveLocalIdentityReadyUseCase(
                identityRepository = get(),
                localIdentityProfileRepository = get()
            )
        }

        factory {
            ObserveIdentityHandshakeStateUseCase(identityExchangeRepository = get())
        }

        single {
            NormalizeLocalPhoneNumberUseCase(phoneNumberNormalizer = get<PhoneNumberNormalizer>())
        }

        single {
            GetLocalIdentityNameUseCase(localIdentityProfileRepository = get<LocalIdentityProfileRepository>())
        }

        single {
            SaveLocalPhoneNameUseCase(localIdentityProfileRepository = get<LocalIdentityProfileRepository>())
        }

        single<IdentityShareRepository> {
            IdentityShareRepositoryImpl()
        }

        factory {
            DecodeSharedIdentityUseCase(identityShareRepository = get<IdentityShareRepository>())
        }
        factory { EncodeSharedIdentityUseCase(repository = get<IdentityShareRepository>()) }
        factory { GetDirectIdentitySetupModeUseCase(repository = get()) }
        factory { ResetDirectIdentitySetupModeUseCase(repository = get()) }

        factory {
            CreateSharedIdentityUseCase(
                getPublicIdentity = get<GetPublicIdentityUseCase>(),
                localIdentityProfileRepository = get<LocalIdentityProfileRepository>(),
                phoneNumberNormalizer = get<PhoneNumberNormalizer>(),
                identityShareRepository = get<IdentityShareRepository>()
            )
        }

        factory { CheckRestorableIdentityUseCase(identityRepository = get()) }
        factory {
            SaveRestoredIdentityUseCase(
                identityRepository = get(),
                saveLocalPhoneName = get()
            )
        }

        factory { ObserveLastBackupAtUseCase(repository = get()) }
        viewModel {
            IdentityOverviewViewModel(
                getPublicIdentity = get(),
                getLocalPhoneNumber = get(),
                observeLastBackupAt = get(),
                observeLocalProfilePicture = get(),
                consumeAvatarEditResult = get(),
                setLocalProfilePicture = get(),
                removeLocalProfilePicture = get(),
                observePhoneVerificationLimitReached = get(),
                observePhoneNumberBinding = get(),
                claimPhoneNumber = get()
            )
        }
        viewModel {
            IdentityCreateViewModel(
                savedStateHandle = get(),
                getIdentityStatus = get(),
                getLocalPhoneNumber = get(),
                normalizePhoneNumber = get(),
                saveLocalPhoneName = get(),
                createIdentity = get()
            )
        }
        viewModel {
            IdentityRepairViewModel(
                repairIdentityFromBackup = get(),
                resetIdentity = get()
            )
        }

        viewModel {
            IdentityDetailsViewModel(
                getPublicIdentity = get<GetPublicIdentityUseCase>()
            )
        }

        viewModel {
            ShareIdentityViewModel(
                createSharedIdentity = get<CreateSharedIdentityUseCase>()
            )
        }

        singleOf(::ObserveDirectIdentitySetupModeUseCase)
        singleOf(::SetDirectIdentitySetupModeUseCase)
        singleOf(::CheckDirectPeerAuthorizedUseCase)
        singleOf(::ApplyPeerProfilePictureUseCase)
        singleOf(::RequireApprovedIdentityPinnedUseCase)
        singleOf(::GetTrustedGroupAuthorityUseCase)
        singleOf(::LoadMutualMemberIdentityUseCase)
        singleOf(::FindDirectAuthorizationBlockUseCase)
    }
