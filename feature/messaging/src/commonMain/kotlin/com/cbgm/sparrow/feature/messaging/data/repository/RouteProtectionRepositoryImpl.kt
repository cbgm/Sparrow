package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.data.datasource.RouteStateLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.dto.RouteStateDto
import com.cbgm.sparrow.feature.messaging.domain.model.RouteProtection
import com.cbgm.sparrow.feature.messaging.domain.repository.RouteProtectionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The shield's part of the app's one [RouteStateDto]; the waiting banner reads the same state. */
internal class RouteProtectionRepositoryImpl(
    routeStateLocalDataSource: RouteStateLocalDataSource,
    scope: CoroutineScope
) : RouteProtectionRepository {
    override val protection: StateFlow<RouteProtection> =
        routeStateLocalDataSource.state
            .map { state -> state.protection }
            .stateIn(scope, SharingStarted.Eagerly, routeStateLocalDataSource.state.value.protection)
}
