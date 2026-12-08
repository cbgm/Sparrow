package com.cbgm.sparrow.feature.settings.presentation.applock.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.cbgm.sparrow.core.ui.component.SparrowAlertDialog
import com.cbgm.sparrow.core.ui.component.SparrowDialogAction
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.applock.presentation.AppLockPatternGrid
import com.cbgm.sparrow.feature.settings.presentation.applock.model.AppLockPatternEditorError
import com.cbgm.sparrow.feature.settings.presentation.applock.model.AppLockPatternType
import com.cbgm.sparrow.feature.settings.presentation.applock.model.PatternEditorMode
import com.cbgm.sparrow.feature.settings.presentation.applock.model.PatternEditorState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_cancel
import com.cbgm.sparrow.resources.feature_applock_draw_pattern
import com.cbgm.sparrow.resources.feature_applock_draw_pattern_again
import com.cbgm.sparrow.resources.feature_applock_draw_pattern_to_remove
import com.cbgm.sparrow.resources.feature_applock_pattern_mismatch
import com.cbgm.sparrow.resources.feature_applock_pattern_saved_failed
import com.cbgm.sparrow.resources.feature_applock_pattern_too_short
import com.cbgm.sparrow.resources.feature_applock_pattern_verification_failed
import com.cbgm.sparrow.resources.feature_applock_removal_pattern_mismatch
import com.cbgm.sparrow.resources.feature_applock_unlock_pattern
import com.cbgm.sparrow.resources.feature_applock_wipe_pattern
import com.cbgm.sparrow.resources.feature_applock_wipe_pattern_must_differ
import org.jetbrains.compose.resources.stringResource

@Composable
fun AppLockPatternEditorDialog(
    editor: PatternEditorState,
    onPatternDrawn: (List<Int>) -> Unit,
    onDismiss: () -> Unit
) {
    val title = when (editor.type) {
        AppLockPatternType.UNLOCK -> stringResource(Res.string.feature_applock_unlock_pattern)
        AppLockPatternType.WIPE -> stringResource(Res.string.feature_applock_wipe_pattern)
    }
    val instruction = when {
        editor.mode == PatternEditorMode.REMOVE -> stringResource(Res.string.feature_applock_draw_pattern_to_remove)
        editor.firstPattern == null -> stringResource(Res.string.feature_applock_draw_pattern)
        else -> stringResource(Res.string.feature_applock_draw_pattern_again)
    }

    SparrowAlertDialog(
        isVisible = true,
        onDismissRequest = { if (!editor.isSaving) onDismiss() },
        title = title,
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
            ) {
                Text(instruction)
                AppLockPatternGrid(
                    enabled = !editor.isSaving,
                    onPatternCompleted = onPatternDrawn,
                    modifier = Modifier.padding(vertical = MaterialTheme.spacing.medium)
                )
                editor.error?.let { error ->
                    val message = when (error) {
                        AppLockPatternEditorError.TOO_SHORT ->
                            stringResource(Res.string.feature_applock_pattern_too_short)
                        AppLockPatternEditorError.MISMATCH ->
                            stringResource(Res.string.feature_applock_pattern_mismatch)
                        AppLockPatternEditorError.SAME_AS_UNLOCK ->
                            stringResource(Res.string.feature_applock_wipe_pattern_must_differ)
                        AppLockPatternEditorError.SAVE_FAILED ->
                            stringResource(Res.string.feature_applock_pattern_saved_failed)
                        AppLockPatternEditorError.DOES_NOT_MATCH ->
                            stringResource(Res.string.feature_applock_removal_pattern_mismatch)
                        AppLockPatternEditorError.VERIFY_FAILED ->
                            stringResource(Res.string.feature_applock_pattern_verification_failed)
                    }
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            SparrowDialogAction(
                onClick = onDismiss,
                enabled = !editor.isSaving,
                text = stringResource(Res.string.base_cancel),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}
