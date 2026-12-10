package com.cbgm.sparrow.feature.backup.domain.model

/** What goes into a backup besides the identity, contacts and groups, which are always in it. */
data class BackupContent(
    val includeMessages: Boolean,
    val includeAttachments: Boolean
)
