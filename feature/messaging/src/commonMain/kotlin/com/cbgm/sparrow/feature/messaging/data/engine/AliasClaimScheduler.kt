package com.cbgm.sparrow.feature.messaging.data.engine

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.data.datasource.AliasClaimRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.RoutingIdLocalDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

/**
 * Phone aliases go to the Control Planes through the relays. They are claimed at start and again every
 * [ALIAS_CLAIM_INTERVAL_MILLISECONDS], which renews their binding and the invitation mailbox; a claim no Control
 * Plane answered is repeated after [ALIAS_CLAIM_RETRY_MILLISECONDS]; a requested claim (after a phone verification)
 * runs at once.
 */
internal class AliasClaimScheduler(
    private val aliasClaimRemoteDataSource: AliasClaimRemoteDataSource,
    private val routingIdDataSource: RoutingIdLocalDataSource
) {
    private val logger = SparrowLog.withTag("AliasClaimScheduler")

    suspend fun run() {
        while (currentCoroutineContext().isActive) {
            val bound =
                safeSuspendCall(logFailure = false) { aliasClaimRemoteDataSource.claim(routingIdDataSource.getLocalRoutingId().getOrThrow()) }
                    .onFailure { failure ->
                        if (failure is CancellationException) throw failure
                        logger.warn { "Phone alias claim failed: ${failure::class.simpleName}" }
                    }.getOrDefault(emptySet())
            val wait = if (bound.isEmpty()) ALIAS_CLAIM_RETRY_MILLISECONDS else ALIAS_CLAIM_INTERVAL_MILLISECONDS
            withTimeoutOrNull(wait.milliseconds) { aliasClaimRemoteDataSource.awaitClaimRequest() }
        }
    }

    private companion object {
        const val ALIAS_CLAIM_INTERVAL_MILLISECONDS = 6L * 60L * 60L * 1_000L
        const val ALIAS_CLAIM_RETRY_MILLISECONDS = 60_000L
    }
}
