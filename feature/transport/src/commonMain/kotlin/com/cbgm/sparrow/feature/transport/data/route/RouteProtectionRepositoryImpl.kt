package com.cbgm.sparrow.feature.transport.data.route

import com.cbgm.sparrow.feature.transport.data.preferences.TransportPreferencesLocalDataSource
import com.cbgm.sparrow.feature.transport.domain.model.CircuitStatus
import com.cbgm.sparrow.feature.transport.domain.model.RouteProtection
import com.cbgm.sparrow.feature.transport.domain.port.CircuitPort
import com.cbgm.sparrow.feature.transport.domain.repository.RouteProtectionRepository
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

/**
 * The [RouteProtection], where anything less than protected counts only once it lasted [SETTLE_MILLISECONDS]: a
 * circuit that is rebuilt for a moment changes nothing on screen. One state for the whole app, so the shield in the
 * chats and Onion routing always agree, however late a screen starts watching; a circuit being built keeps the last
 * state. After the user chose another number of hops, what that choice gets shows at once.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class RouteProtectionRepositoryImpl(
    circuits: CircuitPort,
    preferences: TransportPreferencesLocalDataSource,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) : RouteProtectionRepository {
    override val protection: StateFlow<RouteProtection> =
        flow {
            var shownHopChoice: Int? = null
            combine(circuits.status, preferences.observeSendsDirectly(), ::protectionOf)
                .filterNotNull()
                .distinctUntilChanged()
                .transformLatest { state ->
                    // The user chose another number of hops: what that choice gets shows at once, not after a while.
                    val choiceChanged = shownHopChoice != null && shownHopChoice != state.requestedHopCount
                    if (state.protection != RouteProtection.PROTECTED && !choiceChanged) delay(SETTLE_MILLISECONDS.milliseconds)
                    shownHopChoice = state.requestedHopCount
                    emit(state.protection)
                }.collect { protection -> emit(protection) }
        }.stateIn(scope, SharingStarted.Eagerly, RouteProtection.PROTECTED)

    private data class ProtectionState(
        val protection: RouteProtection,
        val requestedHopCount: Int
    )

    /** Null while a circuit is being built: that alone changes nothing. */
    private fun protectionOf(
        status: CircuitStatus,
        sendsDirectly: Boolean
    ): ProtectionState? =
        when (status) {
            CircuitStatus.Building -> null
            is CircuitStatus.Connected ->
                ProtectionState(
                    protection = if (status.hopCount < status.requestedHopCount) RouteProtection.REDUCED else RouteProtection.PROTECTED,
                    requestedHopCount = status.requestedHopCount
                )
            is CircuitStatus.Unavailable ->
                ProtectionState(
                    protection = if (sendsDirectly) RouteProtection.DIRECT else RouteProtection.REDUCED,
                    requestedHopCount = status.requestedHopCount
                )
        }

    private companion object {
        const val SETTLE_MILLISECONDS = 15_000L
    }
}
