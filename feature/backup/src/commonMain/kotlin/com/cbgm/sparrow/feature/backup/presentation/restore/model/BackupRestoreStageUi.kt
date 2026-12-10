package com.cbgm.sparrow.feature.backup.presentation.restore.model

enum class BackupRestoreStageUi {
    IDLE,
    SELECTING,
    PASSWORD,
    RESTORING,
    VERIFYING,
    RESTORING_DATA,
    COMPLETED,
    DISMISSED
}
