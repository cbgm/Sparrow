package com.cbgm.sparrow.feature.transport.data.route

import com.cbgm.sparrow.feature.transport.domain.model.RouteProtection
import com.cbgm.sparrow.feature.transport.domain.repository.RouteProtectionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The shield's part of the app's one [RouteState]; the waiting banner reads the same state. */
internal class RouteProtectionRepositoryImpl(
    routeState: RouteStateSource,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) : RouteProtectionRepository {
    override val protection: StateFlow<RouteProtection> =
        routeState.state
            .map { state -> state.protection }
            .stateIn(scope, SharingStarted.Eagerly, routeState.state.value.protection)
}
