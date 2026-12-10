package com.cbgm.sparrow.feature.backup.presentation.restore.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.cbgm.sparrow.core.ui.component.SparrowAlertDialog
import com.cbgm.sparrow.core.ui.component.SparrowDialogAction
import com.cbgm.sparrow.core.ui.component.SparrowInputField
import com.cbgm.sparrow.feature.backup.presentation.restore.model.BackupRestoreUiState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_backup_password
import com.cbgm.sparrow.resources.base_cancel
import com.cbgm.sparrow.resources.base_restore
import com.cbgm.sparrow.resources.feature_backup_restore_password_hint
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun BackupRestorePasswordDialog(
    state: BackupRestoreUiState,
    onPasswordChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    SparrowAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.base_restore),
        text = {
            Column {
                Text(stringResource(Res.string.feature_backup_restore_password_hint))
                SparrowInputField(
                    value = state.password,
                    onValueChange = onPasswordChange,
                    label = stringResource(Res.string.base_backup_password),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    isSingleLine = true
                )
            }
        },
        confirmButton = {
            SparrowDialogAction(
                enabled = state.canConfirm,
                onClick = onConfirm,
                text = stringResource(Res.string.base_restore)
            )
        },
        dismissButton = {
            SparrowDialogAction(
                onClick = onDismiss,
                text = stringResource(Res.string.base_cancel),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        isVisible = state.isDialogVisible
    )
}
