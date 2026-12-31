package com.cbgm.sparrow.feature.backup.presentation.restore.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cbgm.sparrow.core.ui.component.SparrowMarkProgress
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.backup.presentation.restore.model.BackupRestoreStageUi
import com.cbgm.sparrow.feature.backup.presentation.restore.model.BackupRestoreUiState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_backup_restore_data_progress
import com.cbgm.sparrow.resources.feature_backup_restore_data_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Shown while a full backup's chats and files are put back; it cannot be left, the app starts again after it. */
@Composable
internal fun BackupRestoreProgressScreen(state: BackupRestoreUiState) {
    if (!state.isRestoringData) return
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false)
    ) {
        BackupRestoreProgressContent(state)
    }
}

@Composable
private fun BackupRestoreProgressContent(state: BackupRestoreUiState) {
    val progress by animateFloatAsState(state.progressPercent / PERCENT)
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.padding(MaterialTheme.spacing.screenPadding),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SparrowMarkProgress(progress = progress, modifier = Modifier.size(MARK_SIZE))
            Spacer(Modifier.height(MaterialTheme.spacing.large))
            Text(
                text = stringResource(Res.string.feature_backup_restore_data_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(MaterialTheme.spacing.base))
            Text(
                text = pluralStringResource(
                    Res.plurals.feature_backup_restore_data_progress,
                    state.conversationCount,
                    state.conversationCount,
                    state.progressPercent
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

private const val PERCENT = 100f
private val MARK_SIZE = 240.dp

@Preview
@Composable
private fun BackupRestoreProgressPreview() {
    SparrowTheme {
        BackupRestoreProgressContent(
            BackupRestoreUiState(
                stage = BackupRestoreStageUi.RESTORING_DATA,
                conversationCount = 18,
                progressPercent = 42
            )
        )
    }
}
