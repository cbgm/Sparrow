package com.cbgm.sparrow.feature.messaging.di

import com.cbgm.sparrow.core.crypto.circuit.CircuitCipher
import com.cbgm.sparrow.core.crypto.sealing.SealedMessageCipher
import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeDirectoryCacheDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.OnionRelayRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.RelaySelectionDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.RouteStateLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.repository.CircuitRunner
import com.cbgm.sparrow.feature.messaging.data.repository.DirectSendingPolicy
import com.cbgm.sparrow.feature.messaging.data.repository.RouteProtectionRepositoryImpl
import com.cbgm.sparrow.feature.messaging.domain.port.CircuitPort
import com.cbgm.sparrow.feature.messaging.domain.port.DirectSendingPort
import com.cbgm.sparrow.feature.messaging.domain.port.TransportConnectionPort
import com.cbgm.sparrow.feature.messaging.domain.repository.RouteProtectionRepository
import io.ktor.client.HttpClient
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

/** The onion routes: relay hops, circuits and single relayed requests. */
internal val routeModule =
    module {
        // One selector for the HTTP relay and the circuits, so a relay that failed for one is left out by both.
        single {
            RelaySelectionDataSource(
                nodeDirectoryCacheDataSource = get<NodeDirectoryCacheDataSource>(),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER)),
                preferences = get(),
                // Read when a route is built: the connection manager itself uses the relayed client.
                connectedNodeId = { get<TransportConnectionPort>().connectedNodeId }
            )
        }

        single {
            CircuitRunner(
                httpClient = get<HttpClient>(),
                cipher = get<CircuitCipher>(),
                relaySelectionDataSource = get<RelaySelectionDataSource>(),
                preferences = get()
            )
        } bind CircuitPort::class

        single { RouteStateLocalDataSource(circuits = get(), preferences = get(), scope = get<ApplicationCoroutineScope>()) }

        single<DirectSendingPort> { DirectSendingPolicy(circuits = get(), preferences = get(), routeStateLocalDataSource = get()) }

        single {
            OnionRelayRemoteDataSource(
                relaySelectionDataSource = get<RelaySelectionDataSource>(),
                cipher = get<SealedMessageCipher>(),
                httpClient = get<HttpClient>(),
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
            )
        }

        single<RouteProtectionRepository> { RouteProtectionRepositoryImpl(routeStateLocalDataSource = get(), scope = get<ApplicationCoroutineScope>()) }
    }
