package com.cbgm.sparrow.feature.backup.data.datasource

import com.cbgm.sparrow.data.datastore.SparrowDataStore
import com.cbgm.sparrow.protocol.backup.BackupStatus
import com.cbgm.sparrow.protocol.backup.BackupStatusSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** When the last backup was made and what was in it; shown in the Identity tab and in Settings too. */
internal class BackupStatusDataSource(
    private val dataStore: SparrowDataStore
) : BackupStatusSource {
    override fun observeLastBackup(): Flow<BackupStatus?> =
        combine(
            dataStore.observeLong(KEY_CREATED_AT),
            dataStore.observeBoolean(KEY_MESSAGES),
            dataStore.observeBoolean(KEY_ATTACHMENTS)
        ) { createdAt, messages, attachments ->
            createdAt.takeIf { it > 0L }?.let { BackupStatus(it, messages, attachments) }
        }

    suspend fun save(status: BackupStatus) {
        dataStore.edit {
            putLong(KEY_CREATED_AT, status.createdAtEpochMilliseconds)
            putBoolean(KEY_MESSAGES, status.includesMessages)
            putBoolean(KEY_ATTACHMENTS, status.includesAttachments)
        }
    }

    private companion object {
        const val KEY_CREATED_AT = "backup.last.created_at"
        const val KEY_MESSAGES = "backup.last.messages"
        const val KEY_ATTACHMENTS = "backup.last.attachments"
    }
}
