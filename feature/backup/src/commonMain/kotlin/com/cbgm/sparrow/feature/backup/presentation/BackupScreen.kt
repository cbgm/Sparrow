package com.cbgm.sparrow.feature.backup.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.SparrowApprovalButton
import com.cbgm.sparrow.core.ui.component.SparrowBanner
import com.cbgm.sparrow.core.ui.component.SparrowCheckboxRow
import com.cbgm.sparrow.core.ui.component.SparrowOutlinedButton
import com.cbgm.sparrow.core.ui.component.SparrowScrollScaffold
import com.cbgm.sparrow.core.ui.component.SparrowSectionLabel
import com.cbgm.sparrow.core.ui.component.SparrowTopBar
import com.cbgm.sparrow.core.ui.component.screenHorizontalPadding
import com.cbgm.sparrow.core.ui.component.screenListPadding
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.core.util.format.toReadableByteSize
import com.cbgm.sparrow.core.util.time.formatDate
import com.cbgm.sparrow.core.util.time.formatMessageTime
import com.cbgm.sparrow.feature.backup.presentation.component.BackupPasswordDialog
import com.cbgm.sparrow.feature.backup.presentation.component.BackupProgressDialog
import com.cbgm.sparrow.feature.backup.presentation.model.BackupResultUi
import com.cbgm.sparrow.feature.backup.presentation.model.BackupUiEvent
import com.cbgm.sparrow.feature.backup.presentation.model.BackupUiState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_back
import com.cbgm.sparrow.resources.base_backup
import com.cbgm.sparrow.resources.base_backup_missing
import com.cbgm.sparrow.resources.feature_backup_attachments
import com.cbgm.sparrow.resources.feature_backup_attachments_subtitle
import com.cbgm.sparrow.resources.feature_backup_create
import com.cbgm.sparrow.resources.feature_backup_created
import com.cbgm.sparrow.resources.feature_backup_failed
import com.cbgm.sparrow.resources.feature_backup_file_description
import com.cbgm.sparrow.resources.feature_backup_identity
import com.cbgm.sparrow.resources.feature_backup_identity_subtitle
import com.cbgm.sparrow.resources.feature_backup_in_backup
import com.cbgm.sparrow.resources.feature_backup_last
import com.cbgm.sparrow.resources.feature_backup_messages
import com.cbgm.sparrow.resources.feature_backup_messages_subtitle
import com.cbgm.sparrow.resources.feature_backup_never_description
import com.cbgm.sparrow.resources.feature_backup_restore_hint
import com.cbgm.sparrow.resources.feature_backup_share
import org.jetbrains.compose.resources.stringResource

@Composable
fun BackupScreen(
    uiState: BackupUiState,
    onUiEvent: (BackupUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    SparrowScrollScaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { containerColor ->
            SparrowTopBar(
                containerColor = containerColor,
                title = { Text(text = stringResource(Res.string.base_backup)) },
                navigationIcon = {
                    IconButton(onClick = { onUiEvent(BackupUiEvent.BackClicked) }) {
                        Icon(imageVector = SparrowIcons.ArrowBack, contentDescription = stringResource(Res.string.base_back))
                    }
                }
            )
        }
    ) { innerPadding, scrollState ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(screenListPadding(innerPadding))
        ) {
            Column(modifier = Modifier.padding(screenHorizontalPadding())) {
                BackupStatusBanner(lastBackupAtEpochMilliseconds = uiState.lastBackupAtEpochMilliseconds)
                Spacer(Modifier.height(MaterialTheme.spacing.large))
                SparrowSectionLabel(text = stringResource(Res.string.feature_backup_in_backup))
            }
            BackupContentChoices(uiState = uiState, onUiEvent = onUiEvent)
            Column(modifier = Modifier.padding(screenHorizontalPadding())) {
                Spacer(Modifier.height(MaterialTheme.spacing.large))
                SparrowApprovalButton(
                    onClick = { onUiEvent(BackupUiEvent.CreateClicked) },
                    enabled = !uiState.isCreating,
                    content = {
                        if (uiState.isCreating) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(end = MaterialTheme.spacing.small)
                                    .size(Dimens.Button.loadingIndicatorSize),
                                strokeWidth = Dimens.Button.loadingIndicatorStrokeWidth,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Text(text = stringResource(Res.string.feature_backup_create), style = MaterialTheme.typography.bodyMedium)
                    }
                )
                Spacer(Modifier.height(MaterialTheme.spacing.small))
                SparrowOutlinedButton(
                    onClick = { onUiEvent(BackupUiEvent.ShareClicked) },
                    enabled = !uiState.isCreating,
                    content = {
                        Icon(imageVector = SparrowIcons.Share, contentDescription = null)
                        Text(text = stringResource(Res.string.feature_backup_share), style = MaterialTheme.typography.bodyMedium)
                    }
                )
                uiState.result?.let { result ->
                    Spacer(Modifier.height(MaterialTheme.spacing.small))
                    Text(
                        text = stringResource(
                            when (result) {
                                BackupResultUi.CREATED -> Res.string.feature_backup_created
                                BackupResultUi.FAILED -> Res.string.feature_backup_failed
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (result == BackupResultUi.FAILED) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                Spacer(Modifier.height(MaterialTheme.spacing.small))
                Text(
                    text = stringResource(Res.string.feature_backup_restore_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    BackupPasswordDialog(
        isVisible = uiState.showPasswordDialog,
        password = uiState.password,
        passwordRepeat = uiState.passwordRepeat,
        canConfirm = uiState.canConfirmPassword,
        onUiEvent = onUiEvent
    )
    BackupProgressDialog(isVisible = uiState.isCreating)
}

@Composable
private fun BackupStatusBanner(lastBackupAtEpochMilliseconds: Long?) {
    if (lastBackupAtEpochMilliseconds == null) {
        SparrowBanner(
            icon = Icons.Default.WarningAmber,
            accent = MaterialTheme.colorScheme.error,
            title = stringResource(Res.string.base_backup_missing),
            description = stringResource(Res.string.feature_backup_never_description)
        )
    } else {
        SparrowBanner(
            icon = SparrowIcons.ShieldCheck,
            accent = MaterialTheme.colorScheme.tertiary,
            title = stringResource(
                Res.string.feature_backup_last,
                "${formatDate(lastBackupAtEpochMilliseconds)}, ${formatMessageTime(lastBackupAtEpochMilliseconds)}"
            ),
            description = stringResource(Res.string.feature_backup_file_description)
        )
    }
}

@Composable
private fun BackupContentChoices(
    uiState: BackupUiState,
    onUiEvent: (BackupUiEvent) -> Unit
) {
    SparrowCheckboxRow(
        title = stringResource(Res.string.feature_backup_identity),
        subtitle = stringResource(Res.string.feature_backup_identity_subtitle),
        checked = true,
        onCheckedChange = {},
        enabled = false
    )
    SparrowCheckboxRow(
        title = stringResource(Res.string.feature_backup_messages),
        subtitle = uiState.conversationCount?.let { count -> stringResource(Res.string.feature_backup_messages_subtitle, count) },
        checked = uiState.includeMessages,
        onCheckedChange = { included -> onUiEvent(BackupUiEvent.MessagesToggled(included)) },
        enabled = !uiState.isCreating
    )
    SparrowCheckboxRow(
        title = stringResource(Res.string.feature_backup_attachments),
        subtitle = uiState.attachmentBytes?.let { bytes ->
            stringResource(Res.string.feature_backup_attachments_subtitle, bytes.toReadableByteSize())
        },
        checked = uiState.includeAttachments,
        onCheckedChange = { included -> onUiEvent(BackupUiEvent.AttachmentsToggled(included)) },
        enabled = uiState.includeMessages && !uiState.isCreating,
        showDivider = false
    )
}

@Preview
@Composable
private fun BackupScreenPreview() {
    SparrowTheme {
        BackupScreen(
            uiState = BackupUiState(
                lastBackupAtEpochMilliseconds = 1_765_235_400_000L,
                conversationCount = 18,
                attachmentBytes = 432_013_312L
            ),
            onUiEvent = {}
        )
    }
}
