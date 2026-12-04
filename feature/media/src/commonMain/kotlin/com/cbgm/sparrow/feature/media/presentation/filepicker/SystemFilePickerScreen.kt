package com.cbgm.sparrow.feature.media.presentation.filepicker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.cbgm.sparrow.core.ui.component.SparrowApprovalButton
import com.cbgm.sparrow.core.ui.component.SparrowStaticScaffold
import com.cbgm.sparrow.core.ui.component.SparrowTopBar
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.media.presentation.filepicker.model.SystemFilePickerUiEvent
import com.cbgm.sparrow.feature.media.presentation.filepicker.model.SystemFilePickerUiState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_close
import com.cbgm.sparrow.resources.feature_media_file_picker_choose
import com.cbgm.sparrow.resources.feature_media_file_picker_title
import org.jetbrains.compose.resources.stringResource

@Composable
fun SystemFilePickerScreen(
    uiState: SystemFilePickerUiState,
    onUiEvent: (SystemFilePickerUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    SparrowStaticScaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SparrowTopBar(
                title = { Text(stringResource(Res.string.feature_media_file_picker_title)) },
                navigationIcon = {
                    IconButton(onClick = { onUiEvent(SystemFilePickerUiEvent.CloseClicked) }) {
                        Icon(imageVector = SparrowIcons.Close, contentDescription = stringResource(Res.string.base_close))
                    }
                }
            )
        }
    ) { innerPadding ->
        // Behind the system picker nothing is needed; after it returned without files, the user can open it again.
        if (uiState.isReading || uiState.isFinished) return@SparrowStaticScaffold
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(MaterialTheme.spacing.large),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            uiState.errorMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }
            SparrowApprovalButton(
                onClick = { onUiEvent(SystemFilePickerUiEvent.ChooseClicked) },
                text = stringResource(Res.string.feature_media_file_picker_choose),
                fillMaxWidth = false
            )
        }
    }
}
