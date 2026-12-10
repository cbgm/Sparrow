package com.cbgm.sparrow.feature.backup.presentation.restore.model

data class BackupRestoreUiState(
    val stage: BackupRestoreStageUi = BackupRestoreStageUi.IDLE,
    val password: String = "",
    /** Chats in the full backup being restored, shown with the progress. */
    val conversationCount: Int = 0,
    val progressPercent: Int = 0
) {
    val isDialogVisible: Boolean
        get() = stage == BackupRestoreStageUi.PASSWORD || stage == BackupRestoreStageUi.RESTORING
    val isPicking: Boolean
        get() = stage == BackupRestoreStageUi.SELECTING
    val isRestoringData: Boolean
        get() = stage == BackupRestoreStageUi.RESTORING_DATA
    val canConfirm: Boolean
        get() = stage == BackupRestoreStageUi.PASSWORD && password.isNotEmpty()

    override fun toString(): String = "BackupRestoreUiState(stage=$stage, progressPercent=$progressPercent)"
}
