package com.cbgm.sparrow.feature.messaging.data.mailbox

import com.cbgm.sparrow.feature.messaging.domain.repository.InvitationMailboxRepository
import com.cbgm.sparrow.protocol.mailbox.LocalMailboxCredential

internal class InvitationMailboxRepositoryImpl(
    private val dataSource: InvitationMailboxDataSource
) : InvitationMailboxRepository {
    override suspend fun current(): Result<LocalMailboxCredential> = dataSource.current()

    override suspend fun receiving(): Result<List<LocalMailboxCredential>> = dataSource.receiving()
}
