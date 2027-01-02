package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.feature.messaging.data.datasource.InvitationMailboxDataSource
import com.cbgm.sparrow.feature.messaging.domain.model.LocalMailboxCredential
import com.cbgm.sparrow.feature.messaging.domain.repository.InvitationMailboxRepository

internal class InvitationMailboxRepositoryImpl(
    private val dataSource: InvitationMailboxDataSource
) : InvitationMailboxRepository {
    override suspend fun current(): Result<LocalMailboxCredential> = dataSource.current()

    override suspend fun receiving(): Result<List<LocalMailboxCredential>> = dataSource.receiving()
}
