package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential

/** This device's invitation mailboxes: the current one first, then those a renewal replaced, until they expired. */
internal interface InvitationMailboxLocalDataSource {
    suspend fun all(): List<LocalMailboxCredential>

    suspend fun replace(mailboxes: List<LocalMailboxCredential>)
}
