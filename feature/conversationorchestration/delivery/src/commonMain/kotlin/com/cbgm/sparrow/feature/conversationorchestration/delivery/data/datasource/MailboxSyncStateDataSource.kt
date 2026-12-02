package com.cbgm.sparrow.feature.conversationorchestration.delivery.data.datasource

import com.cbgm.sparrow.protocol.mailbox.MailboxSyncSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether the mailboxes are being read ([MailboxSyncSource]); set by the mailbox sync around each run. */
class MailboxSyncStateDataSource : MailboxSyncSource {
    private val synchronizing = MutableStateFlow(false)

    override val isSynchronizing: StateFlow<Boolean> = synchronizing.asStateFlow()

    /** Runs [block] while the state says the mailboxes are being read. */
    suspend fun <T> whileSynchronizing(block: suspend () -> T): T {
        synchronizing.value = true
        return try {
            block()
        } finally {
            synchronizing.value = false
        }
    }
}
