package com.cbgm.sparrow.feature.polls.presentation.create

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.SparrowAlertDialog
import com.cbgm.sparrow.core.ui.component.SparrowDialogAction
import com.cbgm.sparrow.core.ui.component.SparrowInputField
import com.cbgm.sparrow.core.ui.component.SparrowLazyScaffold
import com.cbgm.sparrow.core.ui.component.SparrowSectionLabel
import com.cbgm.sparrow.core.ui.component.SparrowTopBar
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.media.presentation.model.VisualMediaSelectionUi
import com.cbgm.sparrow.feature.polls.presentation.create.component.PollMediaEditor
import com.cbgm.sparrow.feature.polls.presentation.create.component.PollOptionsEditor
import com.cbgm.sparrow.feature.polls.presentation.create.component.PollSettingsSection
import com.cbgm.sparrow.feature.polls.presentation.create.component.previewPollMediaSelections
import com.cbgm.sparrow.feature.polls.presentation.create.model.CreatePollUiEvent
import com.cbgm.sparrow.feature.polls.presentation.create.model.CreatePollUiState
import com.cbgm.sparrow.feature.polls.presentation.create.model.PollOptionEditorUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_back
import com.cbgm.sparrow.resources.base_cancel
import com.cbgm.sparrow.resources.feature_polls_create
import com.cbgm.sparrow.resources.feature_polls_create_title
import com.cbgm.sparrow.resources.feature_polls_description
import com.cbgm.sparrow.resources.feature_polls_description_placeholder
import com.cbgm.sparrow.resources.feature_polls_discard
import com.cbgm.sparrow.resources.feature_polls_discard_draft
import com.cbgm.sparrow.resources.feature_polls_discard_draft_text
import com.cbgm.sparrow.resources.feature_polls_discard_draft_title
import com.cbgm.sparrow.resources.feature_polls_draft_from
import com.cbgm.sparrow.resources.feature_polls_draft_pictures_missing
import com.cbgm.sparrow.resources.feature_polls_infos
import com.cbgm.sparrow.resources.feature_polls_media
import com.cbgm.sparrow.resources.feature_polls_options
import com.cbgm.sparrow.resources.feature_polls_question
import com.cbgm.sparrow.resources.feature_polls_question_placeholder
import com.cbgm.sparrow.resources.feature_polls_settings
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun CreatePollScreen(
    uiState: CreatePollUiState,
    onUiEvent: (CreatePollUiEvent) -> Unit,
    onAddMedia: () -> Unit,
    modifier: Modifier = Modifier
) {
    SparrowLazyScaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { containerColor ->
            CreatePollTopBar(
                containerColor = containerColor,
                canCreate = uiState.canCreate,
                canDiscard = uiState.canDiscard,
                onBack = { onUiEvent(CreatePollUiEvent.BackClicked) },
                onDiscard = { onUiEvent(CreatePollUiEvent.DiscardClicked) },
                onCreate = { onUiEvent(CreatePollUiEvent.CreateClicked) }
            )
        }
    ) { innerPadding, listState ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(MaterialTheme.spacing.screenPadding),
            contentPadding = innerPadding,
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large)
        ) {
            uiState.draftSavedAt?.let { savedAt ->
                item(key = "draft") {
                    Text(
                        text = stringResource(Res.string.feature_polls_draft_from, savedAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item(key = "info") {
                InfoSection(
                    title = stringResource(Res.string.feature_polls_infos),
                    question = uiState.question,
                    description = uiState.description,
                    onUiEvent = onUiEvent
                )
            }
            item(key = "options") {
                OptionsSection(
                    title = stringResource(Res.string.feature_polls_options),
                    options = uiState.options,
                    onUiEvent = onUiEvent
                )
            }
            item(key = "media") {
                MediaSection(
                    title = stringResource(Res.string.feature_polls_media),
                    media = uiState.media,
                    missingPictureCount = uiState.missingPictureCount,
                    onUiEvent = onUiEvent,
                    onAddMedia = onAddMedia
                )
            }
            item(key = "settings") {
                SettingsSection(
                    title = stringResource(Res.string.feature_polls_settings),
                    expiryEnabled = uiState.expiryEnabled,
                    expiryMinutes = uiState.expiryMinutes,
                    expiryInvalid = uiState.expiryInvalid,
                    allowMultipleSelection = uiState.allowMultipleSelection,
                    allowVoteChange = uiState.allowVoteChange,
                    isAnonymous = uiState.isAnonymous,
                    onUiEvent = onUiEvent
                )
            }
        }
    }
    DiscardDraftDialog(
        isVisible = uiState.isDiscardConfirmationVisible,
        onConfirm = { onUiEvent(CreatePollUiEvent.DiscardConfirmed) },
        onDismiss = { onUiEvent(CreatePollUiEvent.DiscardDismissed) }
    )
}

@Composable
private fun DiscardDraftDialog(
    isVisible: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    SparrowAlertDialog(
        isVisible = isVisible,
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.feature_polls_discard_draft_title),
        text = { Text(stringResource(Res.string.feature_polls_discard_draft_text)) },
        dismissButton = {
            SparrowDialogAction(
                onClick = onDismiss,
                text = stringResource(Res.string.base_cancel),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            SparrowDialogAction(
                onClick = onConfirm,
                text = stringResource(Res.string.feature_polls_discard),
                color = MaterialTheme.colorScheme.error
            )
        }
    )
}

@Composable
private fun CreatePollTopBar(
    containerColor: Color,
    canCreate: Boolean,
    canDiscard: Boolean,
    onBack: () -> Unit,
    onDiscard: () -> Unit,
    onCreate: () -> Unit
) {
    SparrowTopBar(
        containerColor = containerColor,
        title = {
            Text(
                text = stringResource(Res.string.feature_polls_create_title)
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = SparrowIcons.ArrowBack,
                    contentDescription = stringResource(Res.string.base_back)
                )
            }
        },
        actions = {
            if (canDiscard) {
                IconButton(onClick = onDiscard) {
                    Icon(
                        imageVector = SparrowIcons.Delete,
                        contentDescription = stringResource(Res.string.feature_polls_discard_draft)
                    )
                }
            }
            IconButton(onClick = onCreate, enabled = canCreate) {
                Icon(
                    imageVector = SparrowIcons.Check,
                    contentDescription = stringResource(Res.string.feature_polls_create)
                )
            }
        }
    )
}

@Composable
private fun InfoSection(
    title: String,
    question: String,
    description: String,
    onUiEvent: (CreatePollUiEvent) -> Unit
) {
    PollSection(title = title) {
        Column(
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
            modifier = Modifier.fillMaxWidth()
        ) {
            SparrowInputField(
                value = question,
                onValueChange = { onUiEvent(CreatePollUiEvent.QuestionChanged(it)) },
                label = stringResource(Res.string.feature_polls_question),
                placeholderText = stringResource(Res.string.feature_polls_question_placeholder),
                minLines = 1,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            SparrowInputField(
                value = description,
                onValueChange = { onUiEvent(CreatePollUiEvent.DescriptionChanged(it)) },
                label = stringResource(Res.string.feature_polls_description),
                placeholderText = stringResource(Res.string.feature_polls_description_placeholder),
                minLines = 1,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun OptionsSection(
    title: String,
    options: List<PollOptionEditorUi>,
    onUiEvent: (CreatePollUiEvent) -> Unit
) {
    PollSection(title = title) {
        PollOptionsEditor(
            options = options,
            onOptionChanged = { id, value ->
                onUiEvent(CreatePollUiEvent.OptionChanged(id, value))
            },
            onRemoveOption = { onUiEvent(CreatePollUiEvent.RemoveOptionClicked(it)) }
        )
    }
}

@Composable
private fun MediaSection(
    title: String,
    media: List<VisualMediaSelectionUi>,
    missingPictureCount: Int,
    onUiEvent: (CreatePollUiEvent) -> Unit,
    onAddMedia: () -> Unit
) {
    PollSection(title = title) {
        if (missingPictureCount > 0) {
            Text(
                text = pluralStringResource(Res.plurals.feature_polls_draft_pictures_missing, missingPictureCount, missingPictureCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        PollMediaEditor(
            media = media,
            onAddMedia = onAddMedia,
            onRemoveMedia = { onUiEvent(CreatePollUiEvent.RemoveMediaClicked(it)) }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    expiryEnabled: Boolean,
    expiryMinutes: String,
    expiryInvalid: Boolean,
    allowMultipleSelection: Boolean,
    allowVoteChange: Boolean,
    isAnonymous: Boolean,
    onUiEvent: (CreatePollUiEvent) -> Unit
) {
    PollSection(title = title) {
        PollSettingsSection(
            expiryEnabled = expiryEnabled,
            expiryMinutes = expiryMinutes,
            expiryInvalid = expiryInvalid,
            allowMultipleSelection = allowMultipleSelection,
            allowVoteChange = allowVoteChange,
            isAnonymous = isAnonymous,
            onExpiryEnabledChanged = {
                onUiEvent(CreatePollUiEvent.ExpiryEnabledChanged(it))
            },
            onExpiryMinutesChanged = { onUiEvent(CreatePollUiEvent.ExpiryMinutesChanged(it)) },
            onMultipleSelectionChanged = {
                onUiEvent(CreatePollUiEvent.MultipleSelectionChanged(it))
            },
            onVoteChangeChanged = { onUiEvent(CreatePollUiEvent.VoteChangeChanged(it)) },
            onAnonymousChanged = { onUiEvent(CreatePollUiEvent.AnonymousChanged(it)) }
        )
    }
}

@Preview
@Composable
private fun CreatePollTopBarPreview() {
    SparrowTheme {
        CreatePollTopBar(
            containerColor = MaterialTheme.colorScheme.background,
            canCreate = true,
            canDiscard = true,
            onBack = {},
            onDiscard = {},
            onCreate = {}
        )
    }
}

@Preview
@Composable
private fun CreatePollScreenDefaultPreview() {
    SparrowTheme {
        CreatePollScreen(
            uiState = CreatePollUiState(
                options = listOf(
                    PollOptionEditorUi("1"),
                    PollOptionEditorUi("2")
                )
            ),
            onUiEvent = {},
            onAddMedia = {}
        )
    }
}

@Composable
private fun PollSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        SparrowSectionLabel(text = title)
        content()
    }
}

@Preview
@Composable
private fun CreatePollScreenPreview() {
    SparrowTheme {
        CreatePollScreen(
            uiState =
                CreatePollUiState(
                    question = "What should we do this weekend?",
                    description = "Let's decide together!",
                    options =
                        listOf(
                            PollOptionEditorUi("1", "Go hiking"),
                            PollOptionEditorUi("2", "Visit a city"),
                            PollOptionEditorUi("3", "Stay at home")
                        ),
                    media = previewPollMediaSelections(),
                    expiryEnabled = true,
                    expiryMinutes = "3600",
                    allowMultipleSelection = true,
                    allowVoteChange = true,
                    isAnonymous = true,
                    canCreate = true
                ),
            onUiEvent = {},
            onAddMedia = {}
        )
    }
}
