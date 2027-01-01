package com.cbgm.sparrow.feature.messaging.di

import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.core.crypto.sealing.SealedMessageCipher
import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.data.datastore.DeviceBoundPreferenceKeys
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import com.cbgm.sparrow.feature.messaging.data.connection.TransportConfig
import com.cbgm.sparrow.feature.messaging.data.controlplane.AliasClaimRegistrar
import com.cbgm.sparrow.feature.messaging.data.controlplane.ControlPlaneCandidateVerifier
import com.cbgm.sparrow.feature.messaging.data.controlplane.ControlPlaneConfigurationRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.controlplane.ControlPlaneDirectoryRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.controlplane.ControlPlaneDirectorySynchronizer
import com.cbgm.sparrow.feature.messaging.data.controlplane.ControlPlaneHealthRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.controlplane.ControlPlaneLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.controlplane.ControlPlaneStatusRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.controlplane.ControlPlaneVouchRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.controlplane.ControlPlaneVouchVerifier
import com.cbgm.sparrow.feature.messaging.data.controlplane.DataStoreControlPlaneLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.controlplane.HttpNodeControlPlaneDirectoryRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.controlplane.InvitationRouteRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.controlplane.KEY_TRUSTED_DIRECTORY_PUBLIC_KEY
import com.cbgm.sparrow.feature.messaging.data.controlplane.NodeControlPlaneDirectoryRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.controlplane.NodeControlPlaneDiscoverySynchronizer
import com.cbgm.sparrow.feature.messaging.data.controlplane.PhoneAttestationRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.controlplane.PhoneAttestationStateDataSource
import com.cbgm.sparrow.feature.messaging.data.controlplane.SignedControlPlaneDirectoryVerifier
import com.cbgm.sparrow.feature.messaging.data.controlplane.SignedDirectoryControlPlaneCandidateVerifier
import com.cbgm.sparrow.feature.messaging.data.directory.NodeDirectoryCache
import com.cbgm.sparrow.feature.messaging.data.directory.NodeDirectoryRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.directory.NodeDirectoryVerifier
import com.cbgm.sparrow.feature.messaging.data.directory.NodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.identity.LocalTransportIdentityDataSource
import com.cbgm.sparrow.feature.messaging.data.mailbox.InvitationMailboxDataSource
import com.cbgm.sparrow.feature.messaging.data.mailbox.MailboxCreationWorkSolver
import com.cbgm.sparrow.feature.messaging.data.repository.PhoneAttestationRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.PhoneNumberBindingRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.route.RelaySelector
import com.cbgm.sparrow.feature.messaging.data.route.relay.ControlPlaneRelayPolicy
import com.cbgm.sparrow.feature.messaging.data.route.relay.NodeDirectoryRelayLoader
import com.cbgm.sparrow.feature.messaging.data.route.relay.OnionRelayClient
import com.cbgm.sparrow.feature.messaging.data.route.relay.OnionRelayEngine
import com.cbgm.sparrow.feature.messaging.data.route.relay.createControlPlaneHttpClient
import com.cbgm.sparrow.feature.messaging.data.routing.RoutingIdLocalDataSource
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
            DataStoreControlPlaneLocalDataSource(dataStore = get(), nodeDirectoryCache = get())
        }

        single<ControlPlaneConfigurationRepository> {
            ControlPlaneConfigurationRepositoryImpl(localDataSource = get<ControlPlaneLocalDataSource>())
        }

        single {
            ControlPlaneRelayPolicy(
                transportConfig = get<TransportConfig>(),
                controlPlaneConfiguration = get<ControlPlaneLocalDataSource>(),
                cache = get<NodeDirectoryCache>()
            )
        }

        // Requests to Control Planes go through two relays, so no Control Plane sees the app's address.
        single<HttpClient>(qualifier = named(CONTROL_PLANE_HTTP_CLIENT_QUALIFIER)) {
            val policy = get<ControlPlaneRelayPolicy>()
            createControlPlaneHttpClient(
                engine =
                    OnionRelayEngine(
                        onion = get<OnionRelayClient>(),
                        directClient = get<HttpClient>().config { expectSuccess = false },
                        requirement = policy::requirement
                    ),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
            )
        }

        single {
            AliasClaimRegistrar(
                controlPlaneHttpClient = get(qualifier = named(CONTROL_PLANE_HTTP_CLIENT_QUALIFIER)),
                controlPlaneConfiguration = get<ControlPlaneLocalDataSource>(),
                relayPolicy = get<ControlPlaneRelayPolicy>(),
                directoryVerifier = get<NodeDirectoryVerifier>(),
                transportConfig = get<TransportConfig>(),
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
        single<PhoneNumberBindingRepository> { PhoneNumberBindingRepositoryImpl(aliasClaims = get(), localIdentity = get()) }
        single<PhoneAttestationRepository> {
            PhoneAttestationRepositoryImpl(remoteDataSource = get(), stateDataSource = get())
        }

        single {
            InvitationRouteRemoteDataSource(
                controlPlaneHttpClient = get(qualifier = named(CONTROL_PLANE_HTTP_CLIENT_QUALIFIER)),
                controlPlaneConfiguration = get<ControlPlaneLocalDataSource>(),
                work = MailboxCreationWorkSolver(get<CryptoHash>()),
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
                work = MailboxCreationWorkSolver(get<CryptoHash>()),
                relays = NodeDirectoryRelayLoader(get<RelaySelector>(), get<NodeEndpointRemoteDataSource>())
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
            SignedControlPlaneDirectoryVerifier(
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER)),
                signatureCrypto = get<DetachedSignatureCrypto>(),
                hash = get<CryptoHash>()
            )
        }

        single {
            ControlPlaneDirectorySynchronizer(
                httpClient = get<HttpClient>(),
                configuration = get<ControlPlaneLocalDataSource>(),
                verifier = get<SignedControlPlaneDirectoryVerifier>(),
                vouchVerifier = ControlPlaneVouchVerifier(get<DetachedSignatureCrypto>(), get<CryptoHash>()),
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
            ControlPlaneDirectoryRepositoryImpl(synchronizer = get<ControlPlaneDirectorySynchronizer>())
        }

        single<NodeControlPlaneDirectoryRemoteDataSource> {
            HttpNodeControlPlaneDirectoryRemoteDataSource(
                httpClient = get<HttpClient>()
            )
        }

        single<ControlPlaneCandidateVerifier> {
            SignedDirectoryControlPlaneCandidateVerifier(
                nodeDirectoryRemoteDataSource = get<NodeDirectoryRemoteDataSource>(),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER)),
                verifier = get<NodeDirectoryVerifier>(),
                transportConfig = get<TransportConfig>()
            )
        }

        single {
            NodeControlPlaneDiscoverySynchronizer(
                source = get<NodeControlPlaneDirectoryRemoteDataSource>(),
                candidateVerifier = get<ControlPlaneCandidateVerifier>(),
                configuration = get<ControlPlaneLocalDataSource>()
            )
        }
    }
