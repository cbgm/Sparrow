package com.cbgm.sparrow.feature.transport.data.route

import com.cbgm.sparrow.feature.transport.FakeTransportPreferencesRepository
import com.cbgm.sparrow.feature.transport.domain.model.CircuitStatus
import com.cbgm.sparrow.feature.transport.domain.port.CircuitPort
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
    private val policy = DirectSendingPolicy(circuits, FakeTransportPreferencesRepository(sendsDirectly = false), waitingGraceMilliseconds = 3_000)

    @Test
    fun circuitsBuiltWithinTheGraceNeverShowAsWaiting() =
        runTest {
            val seen = mutableListOf<Boolean>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { policy.observeWaiting().toList(seen) }

            advanceTimeBy(1_000.milliseconds)
            circuits.status.value = CONNECTED
            advanceTimeBy(5_000.milliseconds)

            assertEquals(listOf(false), seen)
        }

    @Test
    fun aLongerWaitShowsAndEndsAtOnce() =
        runTest {
            val seen = mutableListOf<Boolean>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { policy.observeWaiting().toList(seen) }

            advanceTimeBy(3_001.milliseconds)
            circuits.status.value = CONNECTED

            assertEquals(listOf(false, true, false), seen)
        }

    @Test
    fun theFirstValueComesAtOnceSoNoScreenWaitsForIt() =
        runTest {
            val seen = mutableListOf<Boolean>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { policy.observeWaiting().toList(seen) }

            assertEquals(listOf(false), seen)
        }

    private class FakeCircuits : CircuitPort {
        override val status = MutableStateFlow<CircuitStatus>(CircuitStatus.Building)

        override fun hasCircuit(minimumHopCount: Int): Boolean = error("Not used")

        override suspend fun run() = error("Not used")
    }

    private companion object {
        val CONNECTED = CircuitStatus.Connected(hopCount = 2, requestedHopCount = 2, latencyMilliseconds = 80)
    }
}
