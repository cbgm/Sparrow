package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetReceivingInvitationMailboxesUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetReceivingMailboxCredentialsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.WaitForMailboxEnvelopesUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * Receives what contacts put into this device's mailboxes while the app is open, and what others put into its
 * invitation mailboxes: it keeps waiting at every node that holds some of them (a wait lasts a few seconds, then the
 * next one starts), and as soon as mailboxes hold envelopes they are fetched and processed. Senders put envelopes there
 * themselves, through their circuits, so this is how messages arrive live.
 *
 * Every node is waited at on its own: a node that answers slowly or not at all (its wait runs into a timeout) never
 * holds back what another node reports. Which nodes there are is looked at again every [pauseMilliseconds].
 */
internal class MailboxArrivalListener(
    private val waitForMailboxEnvelopes: WaitForMailboxEnvelopesUseCase,
    private val getReceivingMailboxCredentials: GetReceivingMailboxCredentialsUseCase,
    private val pendingSynchronizer: MailboxPendingSynchronizer,
    private val getReceivingInvitationMailboxes: GetReceivingInvitationMailboxesUseCase,
    private val pauseMilliseconds: Long = DEFAULT_PAUSE_MILLISECONDS
) {
    private val logger = SparrowLog.withTag("MailboxArrivalListener")

    suspend fun listen() {
        coroutineScope {
            val listening = mutableMapOf<String, Job>()
            while (isActive) {
                val nodes = credentials().getOrNull()?.mapTo(mutableSetOf(), LocalMailboxCredential::accessEndpoint)
                if (nodes != null) {
                    listening.entries.removeAll { (node, job) -> (node !in nodes || !job.isActive).also { gone -> if (gone) job.cancel() } }
                    (nodes - listening.keys).forEach { node -> listening[node] = launch { listenAt(node) } }
                }
                delay(pauseMilliseconds.milliseconds)
            }
        }
    }

    /** Waits at [accessEndpoint] again and again, until this device has no mailbox there any more. */
    private suspend fun listenAt(accessEndpoint: String) {
        while (currentCoroutineContext().isActive) {
            val atNode = credentials().getOrNull()?.filter { credential -> credential.accessEndpoint == accessEndpoint } ?: emptyList()
            if (atNode.isEmpty()) return
            receiveOnceKeepingOn(accessEndpoint, atNode)
                .onSuccess { processed -> if (processed > 0) logger.debug { "Mailbox envelopes processed as they arrived: $processed" } }
                .onFailure { error ->
                    logger.info { "Waiting for mailbox envelopes failed (${error.message}); again in ${pauseMilliseconds / 1_000} s" }
                    delay(pauseMilliseconds.milliseconds)
                }
        }
    }

    private suspend fun credentials(): Result<List<LocalMailboxCredential>> =
        safeSuspendCall(logFailure = false) {
            getReceivingMailboxCredentials().getOrThrow() + getReceivingInvitationMailboxes().getOrThrow()
        }

    /** A cancellation that is not the listener's own (a closed circuit) fails this wait only; listening goes on. */
    private suspend fun receiveOnceKeepingOn(
        accessEndpoint: String,
        atNode: List<LocalMailboxCredential>
    ): Result<Int> =
        try {
            safeSuspendCall(logFailure = false) { receiveOnce(accessEndpoint, atNode) }
        } catch (cancellation: CancellationException) {
            currentCoroutineContext().ensureActive()
            Result.failure(cancellation)
        }

    /** Waits once at one node; how many envelopes arrived and were processed. */
    private suspend fun receiveOnce(
        accessEndpoint: String,
        atNode: List<LocalMailboxCredential>
    ): Int {
        val ready = waitForMailboxEnvelopes(accessEndpoint, atNode).getOrThrow()
        if (ready.isEmpty()) return 0
        val processed = pendingSynchronizer.synchronize(atNode.filter { it.deliveryRoute.mailboxId in ready }).getOrThrow()
        // Envelopes that stay (an unknown sender) would make the next wait answer at once.
        if (processed == 0) delay(pauseMilliseconds.milliseconds)
        return processed
    }

    private companion object {
        const val DEFAULT_PAUSE_MILLISECONDS = 5_000L
    }
}
