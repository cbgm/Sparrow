package com.cbgm.sparrow.feature.transport.data.route

import com.cbgm.sparrow.feature.transport.data.preferences.TransportPreferencesLocalDataSource
import com.cbgm.sparrow.feature.transport.domain.model.CircuitHopCount
import com.cbgm.sparrow.feature.transport.domain.model.CircuitStatus
import com.cbgm.sparrow.feature.transport.domain.model.ProtectedRouteMissingException
import com.cbgm.sparrow.feature.transport.domain.port.CircuitPort
import com.cbgm.sparrow.feature.transport.domain.port.DirectSendingPort
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.transformLatest
import kotlin.time.Duration.Companion.milliseconds

internal class DirectSendingPolicy(
    private val circuits: CircuitPort,
    private val preferences: TransportPreferencesLocalDataSource,
    private val waitingGraceMilliseconds: Long = WAITING_GRACE_MILLISECONDS
) : DirectSendingPort {
    /**
     * Whether messages wait for a route. Only a wait that lasts [waitingGraceMilliseconds] counts: the circuits being
     * built at startup, or rebuilt after a short drop, never show as waiting just to disappear again a moment later.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeWaiting(): Flow<Boolean> =
        combine(circuits.status, preferences.observeSendsDirectly()) { status, sendsDirectly -> !sendsDirectly && !status.protects() }
            .distinctUntilChanged()
            .transformLatest { waiting ->
                // "Not waiting" goes out at once, so a screen that combines this never waits for its first value.
                emit(false)
                if (waiting) {
                    delay(waitingGraceMilliseconds.milliseconds)
                    emit(true)
                }
            }.distinctUntilChanged()

    override suspend fun sendsDirectly(): Boolean = preferences.observeSendsDirectly().first()

    override suspend fun checkUnprotectedSendAllowed() {
        if (!preferences.observeSendsDirectly().first() && !circuits.hasCircuit(minimumHopCount = CircuitHopCount.PROTECTING)) {
            throw ProtectedRouteMissingException()
        }
    }

    override fun hasProtectingCircuit(): Boolean = circuits.hasCircuit(minimumHopCount = CircuitHopCount.PROTECTING)

    private fun CircuitStatus.protects(): Boolean = this is CircuitStatus.Connected && hopCount >= CircuitHopCount.PROTECTING

    private companion object {
        // Like the route protection: a reconnect after the app was in the background takes longer than a few seconds.
        const val WAITING_GRACE_MILLISECONDS = 15_000L
    }
}
