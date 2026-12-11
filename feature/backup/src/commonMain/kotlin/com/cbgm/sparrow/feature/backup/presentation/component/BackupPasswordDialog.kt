package com.cbgm.sparrow.feature.backup.presentation.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.SparrowAlertDialog
import com.cbgm.sparrow.core.ui.component.SparrowDialogAction
import com.cbgm.sparrow.core.ui.component.SparrowInputField
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.backup.presentation.model.BackupUiEvent
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_cancel
import com.cbgm.sparrow.resources.feature_backup_continue
import com.cbgm.sparrow.resources.feature_backup_password_description
import com.cbgm.sparrow.resources.feature_backup_password_hint
import com.cbgm.sparrow.resources.feature_backup_password_label
import com.cbgm.sparrow.resources.feature_backup_password_mismatch
import com.cbgm.sparrow.resources.feature_backup_password_repeat
import com.cbgm.sparrow.resources.feature_backup_password_title
import org.jetbrains.compose.resources.stringResource

@Composable
fun BackupPasswordDialog(
    isVisible: Boolean,
    password: String,
    passwordRepeat: String,
    canConfirm: Boolean,
    onUiEvent: (BackupUiEvent) -> Unit
) {
    val mismatch = passwordRepeat.isNotEmpty() && password != passwordRepeat
    SparrowAlertDialog(
        isVisible = isVisible,
        onDismissRequest = { onUiEvent(BackupUiEvent.PasswordDismissed) },
        title = stringResource(Res.string.feature_backup_password_title),
        text = {
            Column {
                Text(text = stringResource(Res.string.feature_backup_password_description))
                Spacer(Modifier.height(MaterialTheme.spacing.base))
                SparrowInputField(
                    value = password,
                    onValueChange = { value -> onUiEvent(BackupUiEvent.PasswordChanged(value)) },
                    label = stringResource(Res.string.feature_backup_password_label),
                    supportingText = stringResource(Res.string.feature_backup_password_hint),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    isSingleLine = true
                )
                Spacer(Modifier.height(MaterialTheme.spacing.small))
                SparrowInputField(
                    value = passwordRepeat,
                    onValueChange = { value -> onUiEvent(BackupUiEvent.PasswordRepeatChanged(value)) },
                    label = stringResource(Res.string.feature_backup_password_repeat),
                    errorText = if (mismatch) stringResource(Res.string.feature_backup_password_mismatch) else "",
                    isError = mismatch,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    isSingleLine = true
                )
            }
        },
        confirmButton = {
            SparrowDialogAction(
                onClick = { onUiEvent(BackupUiEvent.PasswordConfirmed) },
                text = stringResource(Res.string.feature_backup_continue),
                enabled = canConfirm
            )
        },
        dismissButton = {
            SparrowDialogAction(
                onClick = { onUiEvent(BackupUiEvent.PasswordDismissed) },
                text = stringResource(Res.string.base_cancel),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

@Preview
@Composable
private fun BackupPasswordDialogPreview() {
    SparrowTheme {
        BackupPasswordDialog(
            isVisible = true,
            password = "correct horse",
            passwordRepeat = "correct",
            canConfirm = false,
            onUiEvent = {}
        )
    }
}
