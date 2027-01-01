package com.cbgm.sparrow.feature.messaging.di

import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.core.crypto.sealing.SealedMessageCipher
import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.data.datastore.DeviceBoundPreferenceKeys
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import com.cbgm.sparrow.feature.messaging.data.datasource.AliasClaimRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneCandidateRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneDirectorySyncDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneDirectoryVerificationDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneDiscoverySyncDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneHealthRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneRelayDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneVouchDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneVouchRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.DataStoreControlPlaneLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.HttpNodeControlPlaneDirectoryRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.InvitationMailboxDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.InvitationRouteRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.KEY_TRUSTED_DIRECTORY_PUBLIC_KEY
import com.cbgm.sparrow.feature.messaging.data.datasource.LocalTransportIdentityDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.MailboxCreationWorkDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeControlPlaneDirectoryRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeDirectoryCacheDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeDirectoryRelayDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeDirectoryRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeDirectoryVerificationDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.OnionRelayEngineDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.OnionRelayRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.PhoneAttestationRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.PhoneAttestationStateDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.RelaySelectionDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.RoutingIdLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.SignedDirectoryControlPlaneCandidateRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.createControlPlaneHttpClient
import com.cbgm.sparrow.feature.messaging.data.dto.TransportConfigDto
import com.cbgm.sparrow.feature.messaging.data.repository.ControlPlaneConfigurationRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.ControlPlaneDirectoryRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.ControlPlaneStatusRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.PhoneAttestationRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.PhoneNumberBindingRepositoryImpl
import com.cbgm.sparrow.feature.messaging.domain.repository.ControlPlaneConfigurationRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.ControlPlaneDirectoryRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.ControlPlaneStatusRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.PhoneAttestationRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.PhoneNumberBindingRepository
import io.ktor.client.HttpClient
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

/** The Control Planes: their addresses, health, directory and the requests that go to them through relays. */
internal val controlPlaneModule =
    module {
        single<ControlPlaneLocalDataSource> {
            DataStoreControlPlaneLocalDataSource(dataStore = get(), nodeDirectoryCacheDataSource = get())
        }

        single<ControlPlaneConfigurationRepository> {
            ControlPlaneConfigurationRepositoryImpl(localDataSource = get<ControlPlaneLocalDataSource>())
        }

        single {
            ControlPlaneRelayDataSource(
                transportConfigDto = get<TransportConfigDto>(),
                controlPlaneConfiguration = get<ControlPlaneLocalDataSource>(),
                nodeDirectoryCacheDataSource = get<NodeDirectoryCacheDataSource>()
            )
        }

        // Requests to Control Planes go through two relays, so no Control Plane sees the app's address.
        single<HttpClient>(qualifier = named(CONTROL_PLANE_HTTP_CLIENT_QUALIFIER)) {
            val policy = get<ControlPlaneRelayDataSource>()
            createControlPlaneHttpClient(
                engine =
                    OnionRelayEngineDataSource(
                        onionRelayRemoteDataSource = get<OnionRelayRemoteDataSource>(),
                        directClient = get<HttpClient>().config { expectSuccess = false },
                        requirement = policy::requirement
                    ),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
            )
        }

        single {
            AliasClaimRemoteDataSource(
                controlPlaneHttpClient = get(qualifier = named(CONTROL_PLANE_HTTP_CLIENT_QUALIFIER)),
                controlPlaneConfiguration = get<ControlPlaneLocalDataSource>(),
                controlPlaneRelayDataSource = get<ControlPlaneRelayDataSource>(),
                nodeDirectoryVerificationDataSource = get<NodeDirectoryVerificationDataSource>(),
                transportConfigDto = get<TransportConfigDto>(),
                localIdentity = get<LocalTransportIdentityDataSource>(),
                signatureCrypto = get<DetachedSignatureCrypto>(),
                cipher = get<SealedMessageCipher>(),
                routingIdDataSource = get<RoutingIdLocalDataSource>(),
                phoneAttestationState = get<PhoneAttestationStateDataSource>(),
                phoneAttestationRemoteDataSource = get<PhoneAttestationRemoteDataSource>(),
                invitationMailbox = get<InvitationMailboxDataSource>(),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
            )
        }
        single { PhoneAttestationStateDataSource(dataStore = get()) } bind DeviceBoundPreferenceKeys::class
        single<PhoneNumberBindingRepository> { PhoneNumberBindingRepositoryImpl(aliasClaimRemoteDataSource = get(), localIdentity = get()) }
        single<PhoneAttestationRepository> {
            PhoneAttestationRepositoryImpl(remoteDataSource = get(), stateDataSource = get())
        }

        single {
            InvitationRouteRemoteDataSource(
                controlPlaneHttpClient = get(qualifier = named(CONTROL_PLANE_HTTP_CLIENT_QUALIFIER)),
                controlPlaneConfiguration = get<ControlPlaneLocalDataSource>(),
                mailboxCreationWorkDataSource = MailboxCreationWorkDataSource(get<CryptoHash>()),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
            )
        }

        single {
            PhoneAttestationRemoteDataSource(
                controlPlaneHttpClient = get(qualifier = named(CONTROL_PLANE_HTTP_CLIENT_QUALIFIER)),
                controlPlaneConfiguration = get<ControlPlaneLocalDataSource>(),
                pinnedDirectoryKey = { get<SparrowDataStore>().getString(KEY_TRUSTED_DIRECTORY_PUBLIC_KEY) },
                signatureCrypto = get<DetachedSignatureCrypto>(),
                cipher = get<SealedMessageCipher>(),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER)),
                mailboxCreationWorkDataSource = MailboxCreationWorkDataSource(get<CryptoHash>()),
                relayDirectoryDataSource = NodeDirectoryRelayDataSource(get<RelaySelectionDataSource>(), get<NodeEndpointRemoteDataSource>())
            )
        }

        single<ControlPlaneStatusRepository> {
            ControlPlaneStatusRepositoryImpl(
                localDataSource = get<ControlPlaneLocalDataSource>(),
                healthRemoteDataSource =
                    ControlPlaneHealthRemoteDataSource(
                        httpClient = get(qualifier = named(CONTROL_PLANE_HTTP_CLIENT_QUALIFIER))
                    )
            )
        }

        single {
            ControlPlaneDirectoryVerificationDataSource(
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER)),
                signatureCrypto = get<DetachedSignatureCrypto>(),
                hash = get<CryptoHash>()
            )
        }

        single {
            ControlPlaneDirectorySyncDataSource(
                httpClient = get<HttpClient>(),
                configuration = get<ControlPlaneLocalDataSource>(),
                controlPlaneDirectoryVerificationDataSource = get<ControlPlaneDirectoryVerificationDataSource>(),
                controlPlaneVouchDataSource = ControlPlaneVouchDataSource(get<DetachedSignatureCrypto>(), get<CryptoHash>()),
                vouchRemote =
                    ControlPlaneVouchRemoteDataSource(
                        httpClient = get(qualifier = named(CONTROL_PLANE_HTTP_CLIENT_QUALIFIER)),
                        json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
                    ),
                dataStore = get(),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
            )
        }

        single<ControlPlaneDirectoryRepository> {
            ControlPlaneDirectoryRepositoryImpl(controlPlaneDirectorySyncDataSource = get<ControlPlaneDirectorySyncDataSource>())
        }

        single<NodeControlPlaneDirectoryRemoteDataSource> {
            HttpNodeControlPlaneDirectoryRemoteDataSource(
                httpClient = get<HttpClient>()
            )
        }

        single<ControlPlaneCandidateRemoteDataSource> {
            SignedDirectoryControlPlaneCandidateRemoteDataSource(
                nodeDirectoryRemoteDataSource = get<NodeDirectoryRemoteDataSource>(),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER)),
                nodeDirectoryVerificationDataSource = get<NodeDirectoryVerificationDataSource>(),
                transportConfigDto = get<TransportConfigDto>()
            )
        }

        single {
            ControlPlaneDiscoverySyncDataSource(
                source = get<NodeControlPlaneDirectoryRemoteDataSource>(),
                controlPlaneCandidateRemoteDataSource = get<ControlPlaneCandidateRemoteDataSource>(),
                configuration = get<ControlPlaneLocalDataSource>()
            )
        }
    }
