package com.cbgm.sparrow.feature.chats.data.repository

import com.cbgm.sparrow.feature.chats.data.datasource.MailboxSyncDataSource
import com.cbgm.sparrow.feature.chats.domain.repository.MailboxSyncRepository
import kotlinx.coroutines.flow.Flow

internal class MailboxSyncRepositoryImpl(
    private val dataSource: MailboxSyncDataSource
) : MailboxSyncRepository {
    override fun observeSynchronizing(): Flow<Boolean> = dataSource.observeSynchronizing()
}
