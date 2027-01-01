package com.cbgm.sparrow.feature.messaging.di

import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.feature.messaging.data.connection.TransportConfig
import com.cbgm.sparrow.feature.messaging.data.controlplane.ControlPlaneDirectorySynchronizer
import com.cbgm.sparrow.feature.messaging.data.controlplane.ControlPlaneLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.directory.DataStoreNodeDirectoryCache
import com.cbgm.sparrow.feature.messaging.data.directory.DirectoryNodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.directory.HttpNodeDirectoryRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.directory.NodeDirectoryCache
import com.cbgm.sparrow.feature.messaging.data.directory.NodeDirectoryRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.directory.NodeDirectoryVerifier
import com.cbgm.sparrow.feature.messaging.data.directory.NodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.directory.NodeEndpointSelector
import com.cbgm.sparrow.feature.messaging.data.repository.NodeEndpointRepositoryImpl
import com.cbgm.sparrow.feature.messaging.domain.repository.NodeEndpointRepository
import io.ktor.client.HttpClient
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** The signed node directory: fetching, verifying, caching and picking gateway nodes. */
internal val directoryModule =
    module {
        single<NodeDirectoryCache> {
            DataStoreNodeDirectoryCache(
                dataStore = get(),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
            )
        }

        single {
            NodeDirectoryVerifier(
                signatureCrypto = get<DetachedSignatureCrypto>(),
                cryptoHash = get(),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
            )
        }

        single {
            NodeEndpointSelector(config = get<TransportConfig>())
        }

        single<NodeEndpointRemoteDataSource> {
            DirectoryNodeEndpointRemoteDataSource(
                source = HttpNodeDirectoryRemoteDataSource(httpClient = get(qualifier = named(CONTROL_PLANE_HTTP_CLIENT_QUALIFIER))),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER)),
                cache = get(),
                verifier = get(),
                config = get<TransportConfig>(),
                controlPlaneConfiguration = get<ControlPlaneLocalDataSource>(),
                endpointSelector = get<NodeEndpointSelector>(),
                controlPlaneDirectorySynchronizer = get<ControlPlaneDirectorySynchronizer>(),
                preferences = get()
            )
        }

        single<NodeEndpointRepository> { NodeEndpointRepositoryImpl(remoteDataSource = get<NodeEndpointRemoteDataSource>()) }

        single<NodeDirectoryRemoteDataSource> {
            HttpNodeDirectoryRemoteDataSource(httpClient = get<HttpClient>())
        }
    }
