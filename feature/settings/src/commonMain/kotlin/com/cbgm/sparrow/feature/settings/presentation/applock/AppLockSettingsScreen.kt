package com.cbgm.sparrow.feature.settings.presentation.applock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.SparrowDetailRow
import com.cbgm.sparrow.core.ui.component.SparrowScrollScaffold
import com.cbgm.sparrow.core.ui.component.SparrowSectionLabel
import com.cbgm.sparrow.core.ui.component.SparrowTopBar
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.applock.domain.model.AppLockTimeout
import com.cbgm.sparrow.feature.settings.presentation.applock.components.AppLockFailedAttemptLimitPickerDialog
import com.cbgm.sparrow.feature.settings.presentation.applock.components.AppLockPatternEditorDialog
import com.cbgm.sparrow.feature.settings.presentation.applock.components.AppLockTimeoutDialog
import com.cbgm.sparrow.feature.settings.presentation.applock.model.AppLockPatternType
import com.cbgm.sparrow.feature.settings.presentation.applock.model.AppLockSettingsUiEvent
import com.cbgm.sparrow.feature.settings.presentation.applock.model.AppLockSettingsUiState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_applock_action_failed
import com.cbgm.sparrow.resources.feature_applock_failed_attempts_five
import com.cbgm.sparrow.resources.feature_applock_failed_attempts_off
import com.cbgm.sparrow.resources.feature_applock_failed_attempts_ten
import com.cbgm.sparrow.resources.feature_applock_failed_attempts_three
import com.cbgm.sparrow.resources.feature_applock_pattern_set_tap_to_remove
import com.cbgm.sparrow.resources.feature_applock_security
import com.cbgm.sparrow.resources.feature_applock_setup_pattern
import com.cbgm.sparrow.resources.feature_applock_setup_unlock_first
import com.cbgm.sparrow.resources.feature_applock_timeout
import com.cbgm.sparrow.resources.feature_applock_timeout_five_minutes
import com.cbgm.sparrow.resources.feature_applock_timeout_immediately
import com.cbgm.sparrow.resources.feature_applock_timeout_on_restart
import com.cbgm.sparrow.resources.feature_applock_timeout_one_minute
import com.cbgm.sparrow.resources.feature_applock_timeout_section
import com.cbgm.sparrow.resources.feature_applock_timeout_thirty_minutes
import com.cbgm.sparrow.resources.feature_applock_title
import com.cbgm.sparrow.resources.feature_applock_unlock_pattern
import com.cbgm.sparrow.resources.feature_applock_wipe_after_failed_attempts
import com.cbgm.sparrow.resources.feature_applock_wipe_pattern
import com.cbgm.sparrow.resources.feature_applock_wipe_pattern_optional
import org.jetbrains.compose.resources.stringResource

@Composable
fun AppLockSettingsScreen(
    uiState: AppLockSettingsUiState,
    onUiEvent: (AppLockSettingsUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    SparrowScrollScaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { color ->
            SparrowTopBar(
                title = { Text(stringResource(Res.string.feature_applock_title)) },
                navigationIcon = {
                    IconButton(onClick = { onUiEvent(AppLockSettingsUiEvent.BackClicked) }) {
                        Icon(imageVector = SparrowIcons.ArrowBack, contentDescription = null)
                    }
                },
                containerColor = color
            )
        }
    ) { innerPadding, scrollState ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(
                    top = innerPadding.calculateTopPadding() + MaterialTheme.spacing.medium,
                    bottom = innerPadding.calculateBottomPadding() + MaterialTheme.spacing.large,
                    start = MaterialTheme.spacing.screenPadding,
                    end = MaterialTheme.spacing.screenPadding
                ),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large)
        ) {
            Column {
                SparrowSectionLabel(
                    text = stringResource(Res.string.feature_applock_security),
                    modifier = Modifier.padding(bottom = MaterialTheme.spacing.micro)
                )
                PatternSetting(
                    title = stringResource(Res.string.feature_applock_unlock_pattern),
                    subtitle = if (uiState.settings.enabled) {
                        stringResource(Res.string.feature_applock_pattern_set_tap_to_remove)
                    } else {
                        stringResource(Res.string.feature_applock_setup_pattern)
                    },
                    enabled = true,
                    onClick = { onUiEvent(AppLockSettingsUiEvent.PatternEditorOpened(AppLockPatternType.UNLOCK)) }
                )

                PatternSetting(
                    title = stringResource(Res.string.feature_applock_wipe_pattern),
                    subtitle = when {
                        !uiState.settings.enabled -> stringResource(Res.string.feature_applock_setup_unlock_first)
                        uiState.settings.hasWipePattern -> stringResource(Res.string.feature_applock_pattern_set_tap_to_remove)
                        else -> stringResource(Res.string.feature_applock_wipe_pattern_optional)
                    },
                    enabled = uiState.settings.enabled,
                    onClick = { onUiEvent(AppLockSettingsUiEvent.PatternEditorOpened(AppLockPatternType.WIPE)) }
                )
            }

            Column {
                SparrowSectionLabel(
                    text = stringResource(Res.string.feature_applock_timeout_section),
                    modifier = Modifier.padding(bottom = MaterialTheme.spacing.micro)
                )
                SparrowDetailRow(
                    icon = Icons.Default.Timer,
                    title = stringResource(Res.string.feature_applock_timeout),
                    subtitle = appLockTimeoutLabel(uiState.settings.timeout),
                    enabled = uiState.settings.enabled,
                    onClick = { onUiEvent(AppLockSettingsUiEvent.TimeoutPickerOpened) }
                )
                SparrowDetailRow(
                    icon = Icons.Default.Warning,
                    title = stringResource(Res.string.feature_applock_wipe_after_failed_attempts),
                    subtitle = failedAttemptLimitLabel(uiState.settings.wipeAfterFailedAttempts),
                    enabled = uiState.settings.enabled,
                    onClick = { onUiEvent(AppLockSettingsUiEvent.FailedAttemptLimitPickerOpened) }
                )
            }

            uiState.actionError?.let {
                Text(
                    text = stringResource(Res.string.feature_applock_action_failed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }

    uiState.editor?.let { editor ->
        AppLockPatternEditorDialog(
            editor = editor,
            onPatternDrawn = { onUiEvent(AppLockSettingsUiEvent.PatternDrawn(it)) },
            onDismiss = { onUiEvent(AppLockSettingsUiEvent.PatternEditorDismissed) }
        )
    }

    if (uiState.isTimeoutPickerVisible) {
        AppLockTimeoutDialog(
            selected = uiState.settings.timeout,
            onSelected = { onUiEvent(AppLockSettingsUiEvent.TimeoutSelected(it)) },
            onDismiss = { onUiEvent(AppLockSettingsUiEvent.TimeoutPickerDismissed) },
            label = ::appLockTimeoutLabel
        )
    }

    if (uiState.isFailedAttemptLimitPickerVisible) {
        AppLockFailedAttemptLimitPickerDialog(
            selected = uiState.settings.wipeAfterFailedAttempts,
            onSelected = { onUiEvent(AppLockSettingsUiEvent.FailedAttemptLimitSelected(it)) },
            onDismiss = { onUiEvent(AppLockSettingsUiEvent.FailedAttemptLimitPickerDismissed) },
            label = { attempts -> failedAttemptLimitLabel(attempts) }
        )
    }
}

@Composable
private fun PatternSetting(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    SparrowDetailRow(
        icon = Icons.Default.Lock,
        title = title,
        subtitle = subtitle,
        enabled = enabled,
        onClick = onClick
    )
}

@Composable
private fun failedAttemptLimitLabel(attempts: Int?): String =
    when (attempts) {
        null -> stringResource(Res.string.feature_applock_failed_attempts_off)
        3 -> stringResource(Res.string.feature_applock_failed_attempts_three)
        5 -> stringResource(Res.string.feature_applock_failed_attempts_five)
        10 -> stringResource(Res.string.feature_applock_failed_attempts_ten)
        else -> error("Unsupported failed-attempt limit: $attempts")
    }

@Composable
private fun appLockTimeoutLabel(timeout: AppLockTimeout): String =
    when (timeout) {
        AppLockTimeout.IMMEDIATELY -> stringResource(Res.string.feature_applock_timeout_immediately)
        AppLockTimeout.ONE_MINUTE -> stringResource(Res.string.feature_applock_timeout_one_minute)
        AppLockTimeout.FIVE_MINUTES -> stringResource(Res.string.feature_applock_timeout_five_minutes)
        AppLockTimeout.THIRTY_MINUTES -> stringResource(Res.string.feature_applock_timeout_thirty_minutes)
        AppLockTimeout.ON_RESTART -> stringResource(Res.string.feature_applock_timeout_on_restart)
    }

@Preview
@Composable
private fun AppLockSettingsScreenPreview() {
    SparrowTheme {
        AppLockSettingsScreen(
            uiState = AppLockSettingsUiState(),
            onUiEvent = {}
        )
    }
}
