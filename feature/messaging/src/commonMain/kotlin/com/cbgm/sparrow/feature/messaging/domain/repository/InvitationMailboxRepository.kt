package com.cbgm.sparrow.feature.messaging.domain.repository

import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential

/** This device's invitation mailbox: where anyone without one of its mailbox routes puts packets. */
interface InvitationMailboxRepository {
    /** The mailbox the alias claims name, opened or renewed first when needed. */
    suspend fun current(): Result<LocalMailboxCredential>

    /** Every invitation mailbox that may still hold envelopes. */
    suspend fun receiving(): Result<List<LocalMailboxCredential>>
}
