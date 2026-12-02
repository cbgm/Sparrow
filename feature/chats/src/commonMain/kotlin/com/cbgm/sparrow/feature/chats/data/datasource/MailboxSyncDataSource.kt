package com.cbgm.sparrow.feature.chats.data.datasource

import com.cbgm.sparrow.protocol.mailbox.MailboxSyncSource
import kotlinx.coroutines.flow.Flow

internal class MailboxSyncDataSource(
    private val mailboxSync: MailboxSyncSource
) {
    fun observeSynchronizing(): Flow<Boolean> = mailboxSync.isSynchronizing
}
