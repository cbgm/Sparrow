package com.cbgm.sparrow.feature.chats.domain.repository

import kotlinx.coroutines.flow.Flow

/** Whether envelopes that waited in the mailboxes are being processed right now (the catch-up after a pause). */
interface MailboxSyncRepository {
    fun observeSynchronizing(): Flow<Boolean>
}
