package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.data.datasource.RouteState
import com.cbgm.sparrow.feature.messaging.data.datasource.RouteStateSource
import com.cbgm.sparrow.feature.messaging.domain.model.RouteProtection
import com.cbgm.sparrow.feature.messaging.domain.repository.RouteProtectionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The shield's part of the app's one [RouteState]; the waiting banner reads the same state. */
internal class RouteProtectionRepositoryImpl(
    routeState: RouteStateSource,
    scope: CoroutineScope
) : RouteProtectionRepository {
    override val protection: StateFlow<RouteProtection> =
        routeState.state
            .map { state -> state.protection }
            .stateIn(scope, SharingStarted.Eagerly, routeState.state.value.protection)
}
