package com.cbgm.sparrow.feature.messaging.di

import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.core.crypto.random.SecureRandomGenerator
import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.core.crypto.transport.TransportMessageCipher
import com.cbgm.sparrow.core.crypto.transport.TransportPayloadCodec
import com.cbgm.sparrow.feature.messaging.data.datasource.AliasClaimRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.CircuitFileTransferDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.CircuitMailboxRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.DataStoreInvitationMailboxDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.HttpBlobRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.HttpMailboxRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.InvitationLetterDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.InvitationMailboxDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.InvitationMailboxLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.InvitationRouteRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.LocalTransportIdentityDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.MailboxCreationWorkDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.MailboxRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.MailboxRouteLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.RoomMailboxRouteLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.RoutingIdLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.createMailboxHttpClient
import com.cbgm.sparrow.feature.messaging.data.dto.TransportConfigDto
import com.cbgm.sparrow.feature.messaging.data.repository.BlobRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.CircuitRunner
import com.cbgm.sparrow.feature.messaging.data.repository.InvitationLetterRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.InvitationMailboxRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.MailboxOutgoingWireSender
import com.cbgm.sparrow.feature.messaging.data.repository.MailboxRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.MailboxRouteRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.PhoneAliasOwnerRepositoryImpl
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

        single<InvitationMailboxLocalDataSource> {
            DataStoreInvitationMailboxDataSource(dataStore = get(), json = get(qualifier = named(GATEWAY_JSON_QUALIFIER)))
        }

        single {
            InvitationMailboxDataSource(
                nodeEndpointDataSource = get<NodeEndpointRemoteDataSource>(),
                routingIdDataSource = get<RoutingIdLocalDataSource>(),
                mailboxDataSource = get<MailboxRemoteDataSource>(),
                invitationMailboxLocalDataSource = get<InvitationMailboxLocalDataSource>()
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
                            CircuitMailboxRemoteDataSource(
                                circuits = get<CircuitRunner>(),
                                preferences = get(),
                                directClient = get<HttpClient>()
                            ),
                        json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
                    ),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER)),
                mailboxCreationWorkDataSource = MailboxCreationWorkDataSource(get<CryptoHash>()),
                circuitSlot = get<CircuitRunner>()::slotOf
            )
        }

        single<MailboxRepository> { MailboxRepositoryImpl(remoteDataSource = get<MailboxRemoteDataSource>()) }

        single {
            // Every file transfer gets a circuit of its own, so the blob node does not see the device's address.
            HttpBlobRemoteDataSource(
                fileTransferDataSource =
                    CircuitFileTransferDataSource(
                        circuits = get<CircuitRunner>(),
                        preferences = get(),
                        directClient = get<HttpClient>()
                    ),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER)),
                mailboxCreationWorkDataSource = MailboxCreationWorkDataSource(get<CryptoHash>()),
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
                transportConfigDto = get<TransportConfigDto>(),
                mailboxRoutes = get<MailboxRouteLocalDataSource>(),
                mailboxDataSource = get<MailboxRemoteDataSource>(),
                invitationLetters = get<InvitationLetterDataSource>(),
                phoneAliasBindingLocalDataSource = get<AliasClaimRemoteDataSource>(),
                nodeEndpoints = get<NodeEndpointRemoteDataSource>()
            )
        }
    }
