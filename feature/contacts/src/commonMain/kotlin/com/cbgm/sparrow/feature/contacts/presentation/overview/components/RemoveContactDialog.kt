package com.cbgm.sparrow.feature.contacts.presentation.overview.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.cbgm.sparrow.core.ui.component.SparrowAlertDialog
import com.cbgm.sparrow.core.ui.component.SparrowDialogAction
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_contacts_remove_dialog_cancel
import com.cbgm.sparrow.resources.feature_contacts_remove_dialog_confirm
import com.cbgm.sparrow.resources.feature_contacts_remove_dialog_message
import com.cbgm.sparrow.resources.feature_contacts_remove_dialog_title
import com.cbgm.sparrow.resources.feature_contacts_unnamed_contact
import org.jetbrains.compose.resources.stringResource

@Composable
fun RemoveContactDialog(
    isVisible: Boolean,
    contactName: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    SparrowAlertDialog(
        isVisible = isVisible,
        onDismissRequest = onDismiss,
        title = stringResource(
            Res.string.feature_contacts_remove_dialog_title,
            contactName ?: stringResource(Res.string.feature_contacts_unnamed_contact)
        ),
        text = {
            Text(stringResource(Res.string.feature_contacts_remove_dialog_message))
        },
        dismissButton = {
            SparrowDialogAction(
                onClick = onDismiss,
                text = stringResource(Res.string.feature_contacts_remove_dialog_cancel),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            SparrowDialogAction(
                onClick = onConfirm,
                text = stringResource(Res.string.feature_contacts_remove_dialog_confirm),
                color = MaterialTheme.colorScheme.error
            )
        }
    )
}
