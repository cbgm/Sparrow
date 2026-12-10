package com.cbgm.sparrow.feature.backup.presentation.component

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.SparrowAlertDialog
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_backup
import com.cbgm.sparrow.resources.feature_backup_creating
import org.jetbrains.compose.resources.stringResource

/** Shown while the backup is written; it cannot be dismissed, the work finishes or fails on its own. */
@Composable
fun BackupProgressDialog(isVisible: Boolean) {
    SparrowAlertDialog(
        isVisible = isVisible,
        onDismissRequest = {},
        title = stringResource(Res.string.base_backup),
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(Dimens.Button.loadingIndicatorSize))
                Spacer(Modifier.size(MaterialTheme.spacing.base))
                Text(text = stringResource(Res.string.feature_backup_creating))
            }
        },
        confirmButton = {},
        dismissButton = {}
    )
}

@Preview
@Composable
private fun BackupProgressDialogPreview() {
    SparrowTheme {
        BackupProgressDialog(isVisible = true)
    }
}
