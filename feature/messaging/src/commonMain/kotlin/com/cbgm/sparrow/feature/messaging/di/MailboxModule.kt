package com.cbgm.sparrow.feature.messaging.di

import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.core.crypto.random.SecureRandomGenerator
import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.core.crypto.transport.TransportMessageCipher
import com.cbgm.sparrow.core.crypto.transport.TransportPayloadCodec
import com.cbgm.sparrow.feature.messaging.data.blob.HttpBlobRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.connection.TransportConfig
import com.cbgm.sparrow.feature.messaging.data.controlplane.AliasClaimRegistrar
import com.cbgm.sparrow.feature.messaging.data.controlplane.InvitationRouteRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.directory.NodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.identity.LocalTransportIdentityDataSource
import com.cbgm.sparrow.feature.messaging.data.mailbox.DataStoreInvitationMailboxStore
import com.cbgm.sparrow.feature.messaging.data.mailbox.HttpMailboxRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.mailbox.InvitationLetterDataSource
import com.cbgm.sparrow.feature.messaging.data.mailbox.InvitationMailboxDataSource
import com.cbgm.sparrow.feature.messaging.data.mailbox.InvitationMailboxStore
import com.cbgm.sparrow.feature.messaging.data.mailbox.MailboxCreationWorkSolver
import com.cbgm.sparrow.feature.messaging.data.mailbox.MailboxOutgoingWireSender
import com.cbgm.sparrow.feature.messaging.data.mailbox.MailboxRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.mailbox.MailboxRouteLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.mailbox.RoomMailboxRouteLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.repository.BlobRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.InvitationLetterRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.InvitationMailboxRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.MailboxRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.MailboxRouteRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.PhoneAliasOwnerRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.route.circuit.CircuitMailboxEngine
import com.cbgm.sparrow.feature.messaging.data.route.circuit.CircuitRunner
import com.cbgm.sparrow.feature.messaging.data.route.circuit.FileTransferCircuits
import com.cbgm.sparrow.feature.messaging.data.route.circuit.createMailboxHttpClient
import com.cbgm.sparrow.feature.messaging.data.routing.RoutingIdLocalDataSource
import com.cbgm.sparrow.feature.messaging.domain.repository.BlobRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.InvitationLetterRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.InvitationMailboxRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.MailboxRouteRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.OutgoingWireRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.PhoneAliasOwnerRepository
import com.cbgm.sparrow.feature.messaging.domain.rule.RoutingIdGenerator
import com.cbgm.sparrow.feature.messaging.domain.usecase.DeleteBlobUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.DownloadBlobUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.UploadBlobUseCase
import io.ktor.client.HttpClient
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Mailboxes, invitation letters and file transfers, all through the circuits. */
internal val mailboxModule =
    module {
        single<MailboxRouteLocalDataSource> { RoomMailboxRouteLocalDataSource(dao = get()) }

        single<MailboxRouteRepository> {
            MailboxRouteRepositoryImpl(
                dataSource = get<MailboxRouteLocalDataSource>(),
                mailboxDataSource = get<MailboxRemoteDataSource>()
            )
        }

        single<InvitationMailboxStore> {
            DataStoreInvitationMailboxStore(dataStore = get(), json = get(qualifier = named(GATEWAY_JSON_QUALIFIER)))
        }

        single {
            InvitationMailboxDataSource(
                nodeEndpointDataSource = get<NodeEndpointRemoteDataSource>(),
                routingIdDataSource = get<RoutingIdLocalDataSource>(),
                mailboxDataSource = get<MailboxRemoteDataSource>(),
                store = get<InvitationMailboxStore>()
            )
        }

        single<InvitationMailboxRepository> { InvitationMailboxRepositoryImpl(dataSource = get<InvitationMailboxDataSource>()) }

        single<PhoneAliasOwnerRepository> { PhoneAliasOwnerRepositoryImpl(routes = get<InvitationRouteRemoteDataSource>()) }

        single {
            InvitationLetterDataSource(
                routes = get<InvitationRouteRemoteDataSource>(),
                mailboxDataSource = get<MailboxRemoteDataSource>(),
                localIdentity = get<LocalTransportIdentityDataSource>(),
                signatureCrypto = get<DetachedSignatureCrypto>(),
                transportCipher = get<TransportMessageCipher>(),
                payloadCodec = get<TransportPayloadCodec>(),
                routingIdGenerator = get<RoutingIdGenerator>(),
                routingIdDataSource = get<RoutingIdLocalDataSource>(),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
            )
        }
        single<InvitationLetterRepository> { InvitationLetterRepositoryImpl(dataSource = get()) }

        single<MailboxRemoteDataSource> {
            // Mailbox requests go through the circuit, so the mailbox node does not see the device's address.
            HttpMailboxRemoteDataSource(
                httpClient =
                    createMailboxHttpClient(
                        engine =
                            CircuitMailboxEngine(
                                circuits = get<CircuitRunner>(),
                                preferences = get(),
                                directClient = get<HttpClient>()
                            ),
                        json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
                    ),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER)),
                creationWork = MailboxCreationWorkSolver(get<CryptoHash>()),
                circuitSlot = get<CircuitRunner>()::slotOf
            )
        }

        single<MailboxRepository> { MailboxRepositoryImpl(remoteDataSource = get<MailboxRemoteDataSource>()) }

        single {
            // Every file transfer gets a circuit of its own, so the blob node does not see the device's address.
            HttpBlobRemoteDataSource(
                transfers =
                    FileTransferCircuits(
                        circuits = get<CircuitRunner>(),
                        preferences = get(),
                        directClient = get<HttpClient>()
                    ),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER)),
                creationWork = MailboxCreationWorkSolver(get<CryptoHash>()),
                cryptoHash = get<CryptoHash>(),
                nodeEndpointDataSource = get<NodeEndpointRemoteDataSource>(),
                routingIdDataSource = get<RoutingIdLocalDataSource>(),
                randomBytes = get<SecureRandomGenerator>().let { random -> { size -> random.generateBytes(size).getOrThrow() } }
            )
        }
        single<BlobRepository> { BlobRepositoryImpl(remoteDataSource = get<HttpBlobRemoteDataSource>()) }
        single { UploadBlobUseCase(repository = get<BlobRepository>()) }
        single { DownloadBlobUseCase(repository = get<BlobRepository>()) }
        single { DeleteBlobUseCase(repository = get<BlobRepository>()) }

        single<OutgoingWireRepository> {
            MailboxOutgoingWireSender(
                routingIdDataSource = get<RoutingIdLocalDataSource>(),
                transportConfig = get<TransportConfig>(),
                mailboxRoutes = get<MailboxRouteLocalDataSource>(),
                mailboxDataSource = get<MailboxRemoteDataSource>(),
                invitationLetters = get<InvitationLetterDataSource>(),
                aliasBinding = get<AliasClaimRegistrar>(),
                nodeEndpoints = get<NodeEndpointRemoteDataSource>()
            )
        }
    }
