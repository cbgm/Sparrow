package com.cbgm.sparrow.feature.backup.presentation.restore.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.SparrowAlertDialog
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.backup.presentation.restore.model.BackupRestoreStageUi
import com.cbgm.sparrow.feature.backup.presentation.restore.model.BackupRestoreUiState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_backup_restore_data_progress
import com.cbgm.sparrow.resources.feature_backup_restore_data_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Shown while a full backup's chats and files are put back; it cannot be dismissed, the app starts again after it. */
@Composable
internal fun BackupRestoreProgressDialog(state: BackupRestoreUiState) {
    SparrowAlertDialog(
        isVisible = state.isRestoringData,
        onDismissRequest = {},
        title = stringResource(Res.string.feature_backup_restore_data_title),
        text = {
            Column {
                Text(
                    text = pluralStringResource(
                        Res.plurals.feature_backup_restore_data_progress,
                        state.conversationCount,
                        state.conversationCount
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(MaterialTheme.spacing.base))
                LinearProgressIndicator(
                    progress = { state.progressPercent / PERCENT },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {},
        dismissButton = {}
    )
}

private const val PERCENT = 100f

@Preview
@Composable
private fun BackupRestoreProgressDialogPreview() {
    SparrowTheme {
        BackupRestoreProgressDialog(
            BackupRestoreUiState(
                stage = BackupRestoreStageUi.RESTORING_DATA,
                conversationCount = 18,
                progressPercent = 42
            )
        )
    }
}
