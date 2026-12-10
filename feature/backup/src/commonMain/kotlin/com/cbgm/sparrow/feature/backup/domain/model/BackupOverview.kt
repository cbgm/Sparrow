package com.cbgm.sparrow.feature.backup.domain.model

/** What a backup would hold right now, for the backup screen. */
data class BackupOverview(
    val conversationCount: Int,
    val attachmentBytes: Long
)

data class LastBackup(
    val createdAtEpochMilliseconds: Long,
    val includesMessages: Boolean,
    val includesAttachments: Boolean
)
