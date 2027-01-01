package com.cbgm.sparrow.feature.messaging.di

import com.cbgm.sparrow.core.util.phone.PhoneNumberNormalizer
import com.cbgm.sparrow.feature.messaging.data.connection.CountingConnectionKeepAlive
import com.cbgm.sparrow.feature.messaging.data.connection.TransportConfig
import com.cbgm.sparrow.feature.messaging.data.http.createPlatformHttpClient
import com.cbgm.sparrow.feature.messaging.data.identity.LocalTransportIdentityDataSource
import com.cbgm.sparrow.feature.messaging.data.mailbox.createGatewayJson
import com.cbgm.sparrow.feature.messaging.data.preferences.DataStoreTransportPreferencesLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.preferences.TransportPreferencesLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.repository.LocalTransportIdentityRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.RoutingIdRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.TransportPreferencesRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.routing.KeyRoutingIdLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.routing.RoutingIdLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.routing.Sha256RoutingIdGenerator
import com.cbgm.sparrow.feature.messaging.domain.port.ConnectionKeepAlivePort
import com.cbgm.sparrow.feature.messaging.domain.repository.LocalTransportIdentityRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.RoutingIdRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.TransportPreferencesRepository
import com.cbgm.sparrow.feature.messaging.domain.rule.RoutingIdGenerator
import io.ktor.client.HttpClient
import kotlinx.serialization.json.Json
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Configuration, HTTP, preferences and routing IDs the other parts share. */
internal val transportDataModule =
    module {
        single {
            TransportConfig()
        }

        single<HttpClient> {
            createPlatformHttpClient(
                json = get(qualifier = named(GATEWAY_JSON_QUALIFIER))
            )
        }

        single<Json>(qualifier = named(GATEWAY_JSON_QUALIFIER)) {
            createGatewayJson()
        }

        single<RoutingIdGenerator> {
            Sha256RoutingIdGenerator(phoneNumberNormalizer = get<PhoneNumberNormalizer>())
        }

        single { LocalTransportIdentityDataSource() }
        single<LocalTransportIdentityRepository> { LocalTransportIdentityRepositoryImpl(dataSource = get()) }

        single<RoutingIdLocalDataSource> {
            KeyRoutingIdLocalDataSource(
                localIdentity = get<LocalTransportIdentityDataSource>(),
                routingIdGenerator = get<RoutingIdGenerator>()
            )
        }

        single<RoutingIdRepository> { RoutingIdRepositoryImpl(localDataSource = get<RoutingIdLocalDataSource>()) }

        single<TransportPreferencesLocalDataSource> { DataStoreTransportPreferencesLocalDataSource(dataStore = get()) }

        single<TransportPreferencesRepository> {
            TransportPreferencesRepositoryImpl(localDataSource = get<TransportPreferencesLocalDataSource>())
        }

        single<ConnectionKeepAlivePort> { CountingConnectionKeepAlive() }
    }
