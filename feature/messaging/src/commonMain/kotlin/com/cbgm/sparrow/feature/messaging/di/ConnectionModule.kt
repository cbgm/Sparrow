package com.cbgm.sparrow.feature.messaging.di

import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.feature.messaging.data.datasource.AliasClaimRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.AliasClaimScheduleDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneDiscoverySyncDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.ControlPlaneLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeDirectoryRefreshDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.RoutingIdLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.TransportDiagnosticsDataSource
import com.cbgm.sparrow.feature.messaging.data.dto.TransportConfigDto
import com.cbgm.sparrow.feature.messaging.data.repository.CircuitRunner
import com.cbgm.sparrow.feature.messaging.data.repository.HomeNodeConnection
import com.cbgm.sparrow.feature.messaging.data.repository.TransportDiagnosticsRepositoryImpl
import com.cbgm.sparrow.feature.messaging.domain.port.TransportConnectionPort
import com.cbgm.sparrow.feature.messaging.domain.repository.TransportDiagnosticsRepository
import org.koin.dsl.module

/** The home node connection and its diagnostics. */
internal val connectionModule =
    module {
        single {
            TransportDiagnosticsDataSource(
                controlPlaneConfiguration = get<ControlPlaneLocalDataSource>(),
                transportConfigDto = get<TransportConfigDto>()
            )
        }

        single {
            HomeNodeConnection(
                circuits = get<CircuitRunner>(),
                aliasClaimScheduleDataSource = AliasClaimScheduleDataSource(aliasClaimRemoteDataSource = get<AliasClaimRemoteDataSource>(), routingIdDataSource = get<RoutingIdLocalDataSource>()),
                routingIdDataSource = get<RoutingIdLocalDataSource>(),
                nodeEndpointDataSource = get<NodeEndpointRemoteDataSource>(),
                nodeDirectoryRefreshDataSource =
                    NodeDirectoryRefreshDataSource(
                        nodeEndpointDataSource = get<NodeEndpointRemoteDataSource>(),
                        controlPlaneDiscoverySyncDataSource = get<ControlPlaneDiscoverySyncDataSource>(),
                        transportConfigDto = get<TransportConfigDto>(),
                        diagnostics = get<TransportDiagnosticsDataSource>()
                    ),
                diagnostics = get<TransportDiagnosticsDataSource>(),
                applicationScope = get<ApplicationCoroutineScope>(),
                preferences = get()
            )
        }

        single<TransportConnectionPort> {
            get<HomeNodeConnection>()
        }

        single<TransportDiagnosticsRepository> {
            TransportDiagnosticsRepositoryImpl(
                routingIdDataSource = get<RoutingIdLocalDataSource>(),
                nodeEndpointDataSource = get<NodeEndpointRemoteDataSource>(),
                diagnosticsDataSource = get<TransportDiagnosticsDataSource>()
            )
        }
    }
