package com.cbgm.sparrow.feature.messaging.di

import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.feature.messaging.data.connection.AliasClaimSchedule
import com.cbgm.sparrow.feature.messaging.data.connection.HomeNodeConnection
import com.cbgm.sparrow.feature.messaging.data.connection.NodeDirectoryRefresh
import com.cbgm.sparrow.feature.messaging.data.connection.TransportConfig
import com.cbgm.sparrow.feature.messaging.data.connection.TransportDiagnosticsDataSource
import com.cbgm.sparrow.feature.messaging.data.connection.TransportDiagnosticsRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.controlplane.AliasClaimRegistrar
import com.cbgm.sparrow.feature.messaging.data.controlplane.ControlPlaneLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.controlplane.NodeControlPlaneDiscoverySynchronizer
import com.cbgm.sparrow.feature.messaging.data.directory.NodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.route.circuit.CircuitRunner
import com.cbgm.sparrow.feature.messaging.data.routing.RoutingIdLocalDataSource
import com.cbgm.sparrow.feature.messaging.domain.port.TransportConnectionPort
import com.cbgm.sparrow.feature.messaging.domain.repository.TransportDiagnosticsRepository
import org.koin.dsl.module

/** The home node connection and its diagnostics. */
internal val connectionModule =
    module {
        single {
            TransportDiagnosticsDataSource(
                controlPlaneConfiguration = get<ControlPlaneLocalDataSource>(),
                transportConfig = get<TransportConfig>()
            )
        }

        single {
            HomeNodeConnection(
                circuits = get<CircuitRunner>(),
                aliasClaims = AliasClaimSchedule(aliasClaims = get<AliasClaimRegistrar>(), routingIdDataSource = get<RoutingIdLocalDataSource>()),
                routingIdDataSource = get<RoutingIdLocalDataSource>(),
                nodeEndpointDataSource = get<NodeEndpointRemoteDataSource>(),
                directoryRefresh =
                    NodeDirectoryRefresh(
                        nodeEndpointDataSource = get<NodeEndpointRemoteDataSource>(),
                        controlPlaneDiscoverySynchronizer = get<NodeControlPlaneDiscoverySynchronizer>(),
                        transportConfig = get<TransportConfig>(),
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
