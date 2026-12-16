package com.cbgm.sparrow.feature.chats.data.datasource

import com.cbgm.sparrow.feature.conversationorchestration.api.observer.MailboxSyncObserver
import kotlinx.coroutines.flow.Flow

internal class MailboxSyncDataSource(
    private val mailboxSync: MailboxSyncObserver
) {
    fun observeSynchronizing(): Flow<Boolean> = mailboxSync.isSynchronizing
}
