package com.cbgm.sparrow.feature.messaging.di

import com.cbgm.sparrow.core.util.phone.PhoneNumberNormalizer
import com.cbgm.sparrow.feature.messaging.data.datasource.DataStoreTransportPreferencesLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.KeyRoutingIdLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.LocalTransportIdentityDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.RoutingIdLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.Sha256RoutingIdDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.TransportPreferencesLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.createPlatformHttpClient
import com.cbgm.sparrow.feature.messaging.data.dto.TransportConfigDto
import com.cbgm.sparrow.feature.messaging.data.mapper.createGatewayJson
import com.cbgm.sparrow.feature.messaging.data.repository.CountingConnectionKeepAlive
import com.cbgm.sparrow.feature.messaging.data.repository.LocalTransportIdentityRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.RoutingIdRepositoryImpl
import com.cbgm.sparrow.feature.messaging.data.repository.TransportPreferencesRepositoryImpl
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
            TransportConfigDto()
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
            Sha256RoutingIdDataSource(phoneNumberNormalizer = get<PhoneNumberNormalizer>())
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
