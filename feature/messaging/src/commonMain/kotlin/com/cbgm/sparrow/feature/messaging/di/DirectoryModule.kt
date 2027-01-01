package com.cbgm.sparrow.feature.messaging.di

import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneDirectorySyncDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.DataStoreNodeDirectoryCacheDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.DirectoryNodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.HttpNodeDirectoryRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeDirectoryCacheDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeDirectoryRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeDirectoryVerificationDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeEndpointSelectionDataSource
import com.cbgm.sparrow.feature.messaging.data.dto.TransportConfigDto
import com.cbgm.sparrow.feature.messaging.data.repository.NodeEndpointRepositoryImpl
import com.cbgm.sparrow.feature.messaging.domain.repository.NodeEndpointRepository
import io.ktor.client.HttpClient
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** The signed node directory: fetching, verifying, caching and picking gateway nodes. */
internal val directoryModule =
    module {
        single<NodeDirectoryCacheDataSource> {
            DataStoreNodeDirectoryCacheDataSource(
                dataStore = get(),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
            )
        }

        single {
            NodeDirectoryVerificationDataSource(
                signatureCrypto = get<DetachedSignatureCrypto>(),
                cryptoHash = get(),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
            )
        }

        single {
            NodeEndpointSelectionDataSource(transportConfigDto = get<TransportConfigDto>())
        }

        single<NodeEndpointRemoteDataSource> {
            DirectoryNodeEndpointRemoteDataSource(
                source = HttpNodeDirectoryRemoteDataSource(httpClient = get(qualifier = named(CONTROL_PLANE_HTTP_CLIENT_QUALIFIER))),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER)),
                nodeDirectoryCacheDataSource = get(),
                nodeDirectoryVerificationDataSource = get(),
                transportConfigDto = get<TransportConfigDto>(),
                controlPlaneConfiguration = get<ControlPlaneLocalDataSource>(),
                nodeEndpointSelectionDataSource = get<NodeEndpointSelectionDataSource>(),
                controlPlaneDirectorySyncDataSource = get<ControlPlaneDirectorySyncDataSource>(),
                preferences = get()
            )
        }

        single<NodeEndpointRepository> { NodeEndpointRepositoryImpl(remoteDataSource = get<NodeEndpointRemoteDataSource>()) }

        single<NodeDirectoryRemoteDataSource> {
            HttpNodeDirectoryRemoteDataSource(httpClient = get<HttpClient>())
        }
    }
