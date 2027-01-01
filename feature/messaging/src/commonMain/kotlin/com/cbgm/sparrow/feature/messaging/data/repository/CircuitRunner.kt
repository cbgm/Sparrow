package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.core.crypto.circuit.CircuitCipher
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.messaging.data.datasource.CircuitDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.CircuitHopFailedException
import com.cbgm.sparrow.feature.messaging.data.datasource.RelaySelectionDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.TransportPreferencesLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.dto.RelayHopDto
import com.cbgm.sparrow.feature.messaging.data.repository.CircuitRunner.Companion.NO_SLOT
import com.cbgm.sparrow.feature.messaging.domain.model.CircuitCount
import com.cbgm.sparrow.feature.messaging.domain.model.CircuitStatus
import com.cbgm.sparrow.feature.messaging.domain.model.ProtectedRouteMissingException
import com.cbgm.sparrow.feature.messaging.domain.port.CircuitPort
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.websocket.WebSocketSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

/**
 * Keeps the chosen number of circuits open while it runs ([run], cancelled when the app leaves the foreground), each
 * built with as many of the chosen hops as there are operators running relaying nodes and ending at a session node of
 * a different operator when there are enough operators; each is measured with a ping every
 * [pingIntervalMilliseconds], rebuilt when it fails or a setting changes. Requests are spread across them by a key
 * ([currentCircuit]) and never cross to a circuit of another operator, so no operator sees all of the device's
 * mailboxes. A hop that fails is left out for a while ([RelaySelectionDataSource.recordFailure]).
 */
internal class CircuitRunner internal constructor(
    private val httpClient: HttpClient,
    private val cipher: CircuitCipher,
    private val relaySelectionDataSource: RelaySelectionDataSource,
    private val preferences: TransportPreferencesLocalDataSource,
    private val pingIntervalMilliseconds: Long = DEFAULT_PING_INTERVAL_MILLISECONDS,
    private val openSession: suspend (String) -> WebSocketSession = { url -> httpClient.webSocketSession(url) }
) : CircuitPort {
    private val logger = SparrowLog.withTag("CircuitRunner")
    private val mutableStatus = MutableStateFlow<CircuitStatus>(CircuitStatus.Building)
    override val status: StateFlow<CircuitStatus> = mutableStatus.asStateFlow()
    private val circuits = List(CircuitCount.MAXIMUM) { MutableStateFlow<CircuitDataSource?>(null) }
    private val slotStatuses = List(CircuitCount.MAXIMUM) { MutableStateFlow<CircuitStatus>(CircuitStatus.Building) }

    /** The operator each circuit last ended at: its mailboxes are known there, so they may go there while it is rebuilt. */
    private val sessionOperators = List(CircuitCount.MAXIMUM) { MutableStateFlow<String?>(null) }
    private val activeCount = MutableStateFlow(1)

    /**
     * The operator each circuit being built will end at, from the moment its route is chosen until it is up or failed:
     * circuits built at the same time see each other's choice ([routeChoice]) and end at different operators.
     */
    private val reservedOperators = List(CircuitCount.MAXIMUM) { MutableStateFlow<String?>(null) }
    private val routeChoice = Mutex()

    /** Which circuit requests with [key] (a mailbox or contact) use, as long as the number of circuits stays. */
    internal fun slotOf(key: String): Int = (key.hashCode() and Int.MAX_VALUE) % activeCount.value

    /**
     * An open circuit through at least [minimumHopCount] hops, or null while there is none (being built, failed, too
     * few relaying nodes, or the app is in the background). Without [key] the best one. With [key] the one for it, or
     * while that is rebuilt another one ending at the same operator, which has seen these mailboxes already; never one
     * of another operator, which would then see mailboxes of two circuits together.
     */
    internal fun currentCircuit(
        key: String? = null,
        minimumHopCount: Int = 1
    ): CircuitDataSource? =
        key
            ?.let { circuitFor(slotOf(it), minimumHopCount) }
            ?: usableCircuits(minimumHopCount).takeIf { key == null }?.maxByOrNull { circuit -> circuit.nodeIds.size }

    override fun hasCircuit(minimumHopCount: Int): Boolean = usableCircuits(minimumHopCount).isNotEmpty()

    /** Waits up to [timeoutMilliseconds] for an open circuit through at least [minimumHopCount] hops, for [key] as in [currentCircuit]. */
    internal suspend fun awaitCircuit(
        timeoutMilliseconds: Long,
        minimumHopCount: Int = 1,
        key: String? = null
    ): CircuitDataSource? =
        withTimeoutOrNull(timeoutMilliseconds.milliseconds) {
            combine(circuits) { open -> open.toList() }.first { currentCircuit(key, minimumHopCount) != null }
            currentCircuit(key, minimumHopCount)
        }

    private fun circuitFor(
        slot: Int,
        minimumHopCount: Int
    ): CircuitDataSource? =
        circuits[slot].value?.takeIf { circuit -> circuit.isUsable(minimumHopCount) }
            ?: sessionOperators[slot].value?.let { operator ->
                usableCircuits(minimumHopCount).firstOrNull { circuit -> circuit.sessionOperator == operator }
            }

    /**
     * Builds a circuit of its own for one file transfer, through the chosen hops and ending at a session node the
     * other circuits do not use when there is one, runs [block] on it and closes it: a large transfer does not hold
     * back messages, and no node can link it to the device's mailboxes. Fails with [ProtectedRouteMissingException]
     * when it gets fewer than [minimumHopCount] hops.
     */
    internal suspend fun <T> withOwnCircuit(
        minimumHopCount: Int,
        block: suspend (CircuitDataSource) -> T
    ): T {
        val hopCount = preferences.observeHopCount().first()
        val circuit = build("for a transfer", hopCount, slot = NO_SLOT, TRANSFER_ANSWER_TIMEOUT_MILLISECONDS)
        return try {
            if (circuit.nodeIds.size < minimumHopCount) throw ProtectedRouteMissingException()
            coroutineScope {
                val reading = launch { circuit.readAnswers() }
                try {
                    block(circuit)
                } finally {
                    reading.cancel()
                }
            }
        } finally {
            circuit.close()
        }
    }

    private fun usableCircuits(minimumHopCount: Int): List<CircuitDataSource> =
        circuits.take(activeCount.value).mapNotNull { slot -> slot.value?.takeIf { circuit -> circuit.isUsable(minimumHopCount) } }

    private fun CircuitDataSource.isUsable(minimumHopCount: Int): Boolean = !isClosed && nodeIds.size >= minimumHopCount

    override suspend fun run() {
        combine(preferences.observeHopCount(), preferences.observeCircuitCount()) { hopCount, circuitCount -> hopCount to circuitCount }
            .collectLatest { (hopCount, circuitCount) ->
                activeCount.value = circuitCount
                slotStatuses.forEach { slot -> slot.value = CircuitStatus.Building }
                // Another number of circuits spreads the mailboxes anew.
                sessionOperators.forEach { operator -> operator.value = null }
                publishStatus(hopCount)
                coroutineScope { repeat(circuitCount) { slot -> launch { keepCircuit(slot, hopCount) } } }
            }
    }

    private suspend fun keepCircuit(
        slot: Int,
        hopCount: Int
    ) {
        var retryDelay = FIRST_RETRY_MILLISECONDS
        var hopFailuresInARow = 0
        var next: CircuitDataSource? = null
        while (currentCoroutineContext().isActive) {
            if (next == null) setStatus(slot, hopCount, CircuitStatus.Building)
            try {
                val circuit = next ?: build("${slot + 1}", hopCount, slot)
                next = null
                retryDelay = FIRST_RETRY_MILLISECONDS
                hopFailuresInARow = 0
                sessionOperators[slot].value = circuit.sessionOperator
                circuits[slot].value = circuit
                try {
                    next =
                        coroutineScope {
                            val reading = launch { circuit.readAnswers() }
                            measure(slot, circuit, hopCount).also { reading.cancel() }
                        }
                    // The fuller circuit takes over before the old one closes, so requests always find one.
                    sessionOperators[slot].value = next.sessionOperator
                    circuits[slot].value = next
                } finally {
                    circuits[slot].compareAndSet(circuit, null)
                    circuit.close()
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                // A hop that failed is left out next time, so the next few attempts are not slowed down; when hops
                // keep failing (no network at all) or nobody is to blame, each wait gets longer.
                val hopFailure = failure as? CircuitHopFailedException
                hopFailure?.let { relaySelectionDataSource.recordFailure(it.nodeId) }
                hopFailuresInARow = if (hopFailure != null) hopFailuresInARow + 1 else 0
                val quickRetry = hopFailure != null && hopFailuresInARow <= QUICK_HOP_RETRIES
                val wait = if (quickRetry) FIRST_RETRY_MILLISECONDS else retryDelay
                logger.warn { "Circuit ${slot + 1} failed (${failure.message ?: failure::class.simpleName}); rebuilding in ${wait / 1_000} s" }
                setStatus(slot, hopCount, CircuitStatus.Unavailable(hopCount))
                delay(wait.milliseconds)
                if (!quickRetry) retryDelay = (retryDelay * 2).coerceAtMost(MAXIMUM_RETRY_MILLISECONDS)
            }
        }
    }

    private fun setStatus(
        slot: Int,
        hopCount: Int,
        status: CircuitStatus
    ) {
        slotStatuses[slot].value = status
        publishStatus(hopCount)
    }

    /**
     * The best open circuit's hops and round trip, how many are open and at how many operators they end; building
     * while none is but one is being built.
     */
    private fun publishStatus(hopCount: Int) {
        val active = slotStatuses.take(activeCount.value).map { slot -> slot.value }
        val connected = active.filterIsInstance<CircuitStatus.Connected>()
        val operators =
            (0 until activeCount.value)
                .filter { slot -> slotStatuses[slot].value is CircuitStatus.Connected }
                .mapNotNullTo(HashSet()) { slot -> sessionOperators[slot].value }
        mutableStatus.value =
            connected
                .maxWithOrNull(compareBy<CircuitStatus.Connected> { it.hopCount }.thenByDescending { it.latencyMilliseconds })
                ?.copy(circuitsUp = connected.size, requestedCircuitCount = active.size, sessionOperators = operators.size)
                ?: active.firstOrNull { it is CircuitStatus.Building }
                ?: CircuitStatus.Unavailable(hopCount)
    }

    /** The operators the other circuits end at or are being built towards, so this one ends at another when it can. */
    private fun otherSessionOperators(slot: Int): Set<String> =
        (0 until activeCount.value)
            .filter { index -> index != slot }
            .flatMapTo(HashSet()) { index -> listOfNotNull(circuits[index].value?.sessionOperator, reservedOperators[index].value) }

    /** Builds a circuit for [slot] ([NO_SLOT] for a transfer, which reserves nothing). */
    private suspend fun build(
        name: String,
        hopCount: Int,
        slot: Int,
        answerTimeoutMilliseconds: Long? = null
    ): CircuitDataSource =
        try {
            buildRoute(name, hopCount, chooseRoute(hopCount, slot), answerTimeoutMilliseconds)
        } finally {
            reservedOperators.getOrNull(slot)?.value = null
        }

    private suspend fun chooseRoute(
        hopCount: Int,
        slot: Int
    ): List<RelayHopDto> =
        routeChoice.withLock {
            relaySelectionDataSource.circuitRoute(hopCount, avoidLastOperators = otherSessionOperators(slot)).also { route ->
                reservedOperators.getOrNull(slot)?.value = route.lastOrNull()?.operator
            }
        }

    private suspend fun buildRoute(
        name: String,
        hopCount: Int,
        route: List<RelayHopDto>,
        answerTimeoutMilliseconds: Long?
    ): CircuitDataSource {
        check(route.isNotEmpty()) { "no relaying node known yet" }
        val first = route.first()
        val session =
            try {
                openSession(first.circuitUrl)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (unreachable: Exception) {
                throw CircuitHopFailedException(first.nodeId, "not reachable: ${unreachable::class.simpleName}")
            }
        val circuit = answerTimeoutMilliseconds?.let { timeout -> CircuitDataSource(session, cipher, timeout) } ?: CircuitDataSource(session, cipher)
        try {
            circuit.create(first)
            route.drop(1).forEach { hop -> circuit.extend(hop) }
        } catch (failure: Exception) {
            circuit.close()
            throw failure
        }
        relaySelectionDataSource.recordSuccess(route)
        logger.info {
            "Circuit $name built through ${route.size} hop(s): ${circuit.nodeIds.joinToString(" -> ") { it.take(8) }}" +
                if (route.size < hopCount) " (fewer than the chosen $hopCount: not enough relaying nodes)" else ""
        }
        return circuit
    }

    /** Pings [circuit] until it fails, or until a fuller circuit was built, which it returns. */
    private suspend fun measure(
        slot: Int,
        circuit: CircuitDataSource,
        hopCount: Int
    ): CircuitDataSource {
        while (true) {
            val latency = circuit.ping()
            logger.debug { "Circuit ${slot + 1} round trip: $latency ms" }
            setStatus(slot, hopCount, CircuitStatus.Connected(circuit.nodeIds.size, hopCount, latency))
            delay(pingIntervalMilliseconds.milliseconds)
            fuller(slot, circuit, hopCount)?.let { fuller -> return fuller }
        }
    }

    /**
     * A circuit through more hops than [circuit] once relaying nodes that were missing are back; [circuit] keeps
     * working while it is built, and stays when that fails.
     */
    private suspend fun fuller(
        slot: Int,
        circuit: CircuitDataSource,
        hopCount: Int
    ): CircuitDataSource? {
        val hops = circuit.nodeIds.size
        if (hops >= hopCount || relaySelectionDataSource.circuitRoute(hopCount).size <= hops) return null
        return try {
            val built = build("${slot + 1}", hopCount, slot)
            if (built.nodeIds.size > hops) {
                built
            } else {
                built.close()
                null
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            (failure as? CircuitHopFailedException)?.let { hopFailure -> relaySelectionDataSource.recordFailure(hopFailure.nodeId) }
            logger.info { "Circuit through more hops not built yet (${failure.message ?: failure::class.simpleName}); keeping $hops hop(s)" }
            null
        }
    }

    private companion object {
        const val DEFAULT_PING_INTERVAL_MILLISECONDS = 30_000L
        const val FIRST_RETRY_MILLISECONDS = 5_000L
        const val MAXIMUM_RETRY_MILLISECONDS = 60_000L
        const val QUICK_HOP_RETRIES = 3
        const val NO_SLOT = -1

        /** A chunk of a file takes about a thousand cells through every hop; on a slow network that takes a while. */
        const val TRANSFER_ANSWER_TIMEOUT_MILLISECONDS = 120_000L
    }
}
