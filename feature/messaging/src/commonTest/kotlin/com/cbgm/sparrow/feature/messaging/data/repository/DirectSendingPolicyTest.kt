package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.FakeTransportPreferencesRepository
import com.cbgm.sparrow.feature.messaging.data.datasource.RouteStateLocalDataSource
import com.cbgm.sparrow.feature.messaging.domain.model.CircuitStatus
import com.cbgm.sparrow.feature.messaging.domain.model.RouteProtection
import com.cbgm.sparrow.feature.messaging.domain.port.CircuitPort
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class DirectSendingPolicyTest {
    private val circuits = FakeCircuits()

    @Test
    fun aShortDropNeverShowsAsWaiting() =
        runTest {
            val preferences = FakeTransportPreferencesRepository(sendsDirectly = false)
            val policy = DirectSendingPolicy(circuits, preferences, RouteStateLocalDataSource(circuits, preferences, backgroundScope))
            val seen = mutableListOf<Boolean>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { policy.observeWaiting().toList(seen) }

            circuits.status.value = CircuitStatus.Unavailable(requestedHopCount = 2)
            advanceTimeBy(10_000.milliseconds)
            circuits.status.value = CONNECTED
            advanceTimeBy(20_000.milliseconds)

            assertEquals(listOf(false), seen)
        }

    @Test
    fun aLongerWaitShowsAndEndsAtOnce() =
        runTest {
            val preferences = FakeTransportPreferencesRepository(sendsDirectly = false)
            val policy = DirectSendingPolicy(circuits, preferences, RouteStateLocalDataSource(circuits, preferences, backgroundScope))
            val seen = mutableListOf<Boolean>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { policy.observeWaiting().toList(seen) }

            circuits.status.value = CircuitStatus.Unavailable(requestedHopCount = 2)
            advanceTimeBy(15_001.milliseconds)
            circuits.status.value = CONNECTED
            advanceTimeBy(1.milliseconds)

            assertEquals(listOf(false, true, false), seen)
        }

    @Test
    fun theFirstValueComesAtOnceSoNoScreenWaitsForIt() =
        runTest {
            val preferences = FakeTransportPreferencesRepository(sendsDirectly = false)
            val policy = DirectSendingPolicy(circuits, preferences, RouteStateLocalDataSource(circuits, preferences, backgroundScope))
            val seen = mutableListOf<Boolean>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { policy.observeWaiting().toList(seen) }

            assertEquals(listOf(false), seen)
        }

    private class FakeCircuits : CircuitPort {
        override val status = MutableStateFlow<CircuitStatus>(CircuitStatus.Building)

        override fun hasCircuit(minimumHopCount: Int): Boolean = error("Not used")

        override suspend fun run() = error("Not used")
    }

    @Test
    fun theBannerAndTheShieldChangeTogether() =
        runTest {
            val preferences = FakeTransportPreferencesRepository(sendsDirectly = false)
            val routeState = RouteStateLocalDataSource(circuits, preferences, backgroundScope)
            val policy = DirectSendingPolicy(circuits, preferences, routeState)
            val shield = RouteProtectionRepositoryImpl(routeState, backgroundScope)
            val waiting = mutableListOf<Boolean>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { policy.observeWaiting().toList(waiting) }

            circuits.status.value = CircuitStatus.Unavailable(requestedHopCount = 2)
            advanceTimeBy(15_001.milliseconds)

            assertEquals(listOf(false, true), waiting)
            assertEquals(RouteProtection.REDUCED, shield.protection.value)
        }

    private companion object {
        val CONNECTED = CircuitStatus.Connected(hopCount = 2, requestedHopCount = 2, latencyMilliseconds = 80)
    }
}
