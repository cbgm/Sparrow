package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.FakeTransportPreferencesRepository
import com.cbgm.sparrow.feature.messaging.data.datasource.RouteStateLocalDataSource
import com.cbgm.sparrow.feature.messaging.domain.model.CircuitStatus
import com.cbgm.sparrow.feature.messaging.domain.model.RouteProtection
import com.cbgm.sparrow.feature.messaging.domain.port.CircuitPort
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class RouteProtectionRepositoryImplTest {
    private val circuits = FakeCircuits()

    @Test
    fun aShortDropChangesNothing() =
        runTest {
            val repository = RouteProtectionRepositoryImpl(
                RouteStateLocalDataSource(circuits, FakeTransportPreferencesRepository(sendsDirectly = false), backgroundScope),
                backgroundScope
            )
            circuits.status.value = connected(hops = 2, requested = 2)
            runCurrent()
            circuits.status.value = CircuitStatus.Unavailable(requestedHopCount = 2)
            advanceTimeBy(5_000.milliseconds)

            assertEquals(RouteProtection.PROTECTED, repository.protection.value)
        }

    @Test
    fun moreHopsThanTheNodesAllowShowAtOnce() =
        runTest {
            val repository = RouteProtectionRepositoryImpl(
                RouteStateLocalDataSource(circuits, FakeTransportPreferencesRepository(sendsDirectly = false), backgroundScope),
                backgroundScope
            )
            circuits.status.value = connected(hops = 2, requested = 2)
            runCurrent()
            circuits.status.value = CircuitStatus.Building
            runCurrent()
            circuits.status.value = connected(hops = 2, requested = 3)
            runCurrent()

            assertEquals(RouteProtection.REDUCED, repository.protection.value)
        }

    private fun connected(hops: Int, requested: Int) =
        CircuitStatus.Connected(hopCount = hops, requestedHopCount = requested, latencyMilliseconds = 80)

    private class FakeCircuits : CircuitPort {
        override val status = MutableStateFlow<CircuitStatus>(CircuitStatus.Building)

        override fun hasCircuit(minimumHopCount: Int): Boolean = error("Not used")

        override suspend fun run() = error("Not used")
    }
}
