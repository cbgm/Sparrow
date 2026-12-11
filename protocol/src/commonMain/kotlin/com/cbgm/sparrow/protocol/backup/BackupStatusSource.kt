package com.cbgm.sparrow.protocol.backup

import kotlinx.coroutines.flow.Flow

data class BackupStatus(
    val createdAtEpochMilliseconds: Long,
    val includesMessages: Boolean,
    val includesAttachments: Boolean
)

/** The last backup made on this device, for screens that show it. */
interface BackupStatusSource {
    fun observeLastBackup(): Flow<BackupStatus?>
}
