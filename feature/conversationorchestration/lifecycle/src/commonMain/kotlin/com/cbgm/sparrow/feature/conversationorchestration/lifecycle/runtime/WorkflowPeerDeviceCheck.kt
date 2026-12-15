package com.cbgm.sparrow.feature.conversationorchestration.lifecycle.runtime

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.contacts.domain.usecase.ResolveContactBootstrapRoutingIdUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ResolveContactTransportRoutingIdUseCase
import com.cbgm.sparrow.feature.conversationorchestration.api.command.DirectConversationCommand
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowEngine
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.port.PeerDevicePort
import com.cbgm.sparrow.feature.messaging.domain.usecase.FindPhoneAliasOwnerUseCase
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Before a message goes out: does the contact's phone number still belong to the device we know? A contact who
 * installed Sparrow anew holds the number with a new device, which never reads the old mailbox. Then the contact
 * is reconnected ([DirectConversationCommand.ReconnectConversation]): a new invitation goes to the number, the user
 * confirms the new keys once, and the waiting message is released.
 *
 * Each contact is asked at most every [CHECK_INTERVAL_MILLISECONDS] (in memory): the lookup costs a proof of work and
 * a trip through the relays. A lookup that fails sends the message as before.
 */
internal class WorkflowPeerDeviceCheck(
    private val engine: WorkflowEngine,
    private val resolveContactBootstrapRoutingId: ResolveContactBootstrapRoutingIdUseCase,
    private val resolveContactTransportRoutingId: ResolveContactTransportRoutingIdUseCase,
    private val findPhoneAliasOwner: FindPhoneAliasOwnerUseCase
) : PeerDevicePort {
    private val logger = SparrowLog.withTag("PeerDeviceCheck")
    private val lock = Mutex()
    private val checkedAt = mutableMapOf<String, Long>()

    override suspend fun reconnectIfOnNewDevice(contactId: String): Result<Boolean> =
        safeSuspendCall {
            if (!dueForCheck(contactId)) return@safeSuspendCall false
            val device = resolveContactTransportRoutingId(contactId).getOrNull()
                ?.takeIf { routingId -> routingId.startsWith(DEVICE_ROUTING_ID_PREFIX) }
                ?: return@safeSuspendCall false
            val alias = resolveContactBootstrapRoutingId(contactId).getOrNull() ?: return@safeSuspendCall false
            val owner = findPhoneAliasOwner(alias).getOrElse { error ->
                logger.warn { "Could not check the contact's device: ${error.message}" }
                return@safeSuspendCall false
            }
            if (owner == null || owner == device) return@safeSuspendCall false

            logger.info { "The contact's number belongs to a new device now; inviting it again" }
            engine.run(DirectConversationCommand.ReconnectConversation(contactId)).getOrThrow()
            true
        }

    private suspend fun dueForCheck(contactId: String): Boolean =
        lock.withLock {
            val now = SystemClock.nowEpochMilliseconds()
            val last = checkedAt[contactId]
            if (last != null && now - last < CHECK_INTERVAL_MILLISECONDS) return@withLock false
            checkedAt[contactId] = now
            true
        }

    private companion object {
        const val CHECK_INTERVAL_MILLISECONDS = 10L * 60 * 1_000
        const val DEVICE_ROUTING_ID_PREFIX = "scrouting1_"
    }
}
