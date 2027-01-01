package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.data.datasource.RouteStateLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.TransportPreferencesLocalDataSource
import com.cbgm.sparrow.feature.messaging.domain.model.CircuitHopCount
import com.cbgm.sparrow.feature.messaging.domain.model.ProtectedRouteMissingException
import com.cbgm.sparrow.feature.messaging.domain.port.CircuitPort
import com.cbgm.sparrow.feature.messaging.domain.port.DirectSendingPort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

internal class DirectSendingPolicy(
    private val circuits: CircuitPort,
    private val preferences: TransportPreferencesLocalDataSource,
    private val routeStateLocalDataSource: RouteStateLocalDataSource
) : DirectSendingPort {
    /**
     * Whether messages and changes (group name, description, picture, …) wait for a route: the same settled state as
     * the shield, so both change together. A state flow, so a screen gets its first value at once.
     */
    override fun observeWaiting(): Flow<Boolean> = routeStateLocalDataSource.state.map { state -> state.waiting }.distinctUntilChanged()

    override suspend fun sendsDirectly(): Boolean = preferences.observeSendsDirectly().first()

    override suspend fun checkUnprotectedSendAllowed() {
        if (!preferences.observeSendsDirectly().first() && !circuits.hasCircuit(minimumHopCount = CircuitHopCount.PROTECTING)) {
            throw ProtectedRouteMissingException()
        }
    }

    override fun hasProtectingCircuit(): Boolean = circuits.hasCircuit(minimumHopCount = CircuitHopCount.PROTECTING)
}
