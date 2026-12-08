package com.cbgm.sparrow.feature.transport.data.route

import com.cbgm.sparrow.feature.transport.data.preferences.TransportPreferencesLocalDataSource
import com.cbgm.sparrow.feature.transport.domain.model.CircuitHopCount
import com.cbgm.sparrow.feature.transport.domain.model.CircuitStatus
import com.cbgm.sparrow.feature.transport.domain.model.RouteProtection
import com.cbgm.sparrow.feature.transport.domain.port.CircuitPort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlin.time.Duration.Companion.milliseconds

/** What the route does right now: the shield shows [protection], the waiting banner shows [waiting]. */
internal data class RouteState(
    val protection: RouteProtection,
    val waiting: Boolean
) {
    val isCalm: Boolean get() = protection == RouteProtection.PROTECTED && !waiting

    companion object {
        val CALM = RouteState(RouteProtection.PROTECTED, waiting = false)
    }
}

/**
 * The one route state of the app, so the shield in the top bars and the "waiting" banner always change together,
 * however late a screen starts watching. Anything other than calm counts only once it lasted [SETTLE_MILLISECONDS]:
 * a circuit rebuilt for a moment changes nothing on screen. A circuit being built keeps the last state. After the user
 * chose another number of hops, what that choice gets shows at once.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class RouteStateSource(
    circuits: CircuitPort,
    preferences: TransportPreferencesLocalDataSource,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) {
    val state: StateFlow<RouteState> =
        flow {
            var shownHopChoice: Int? = null
            combine(circuits.status, preferences.observeSendsDirectly(), ::stateOf)
                .filterNotNull()
                .distinctUntilChanged()
                .transformLatest { current ->
                    val choiceChanged = shownHopChoice != null && shownHopChoice != current.requestedHopCount
                    if (!current.state.isCalm && !choiceChanged) delay(SETTLE_MILLISECONDS.milliseconds)
                    shownHopChoice = current.requestedHopCount
                    emit(current.state)
                }.collect { state -> emit(state) }
        }.stateIn(scope, SharingStarted.Eagerly, RouteState.CALM)

    private data class Observed(
        val state: RouteState,
        val requestedHopCount: Int
    )

    /** Null while a circuit is being built: that alone changes nothing. */
    private fun stateOf(
        status: CircuitStatus,
        sendsDirectly: Boolean
    ): Observed? =
        when (status) {
            CircuitStatus.Building -> null
            is CircuitStatus.Connected ->
                Observed(
                    state =
                        RouteState(
                            protection =
                                when {
                                    status.hopCount < status.requestedHopCount -> RouteProtection.REDUCED
                                    else -> RouteProtection.PROTECTED
                                },
                            waiting = !sendsDirectly && status.hopCount < CircuitHopCount.PROTECTING
                        ),
                    requestedHopCount = status.requestedHopCount
                )
            is CircuitStatus.Unavailable ->
                Observed(
                    state =
                        RouteState(
                            protection = if (sendsDirectly) RouteProtection.DIRECT else RouteProtection.REDUCED,
                            waiting = !sendsDirectly
                        ),
                    requestedHopCount = status.requestedHopCount
                )
        }

    private companion object {
        // A reconnect after the app was in the background takes longer than a few seconds.
        const val SETTLE_MILLISECONDS = 15_000L
    }
}
