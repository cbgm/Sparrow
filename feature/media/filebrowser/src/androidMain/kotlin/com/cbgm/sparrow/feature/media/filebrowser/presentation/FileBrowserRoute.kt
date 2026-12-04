package com.cbgm.sparrow.feature.media.filebrowser.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.feature.media.filebrowser.device.FilePickerBackHandler
import com.cbgm.sparrow.feature.media.filebrowser.device.rememberFileAccessLauncher
import com.cbgm.sparrow.feature.media.filebrowser.presentation.model.FileBrowserUiEvent
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun FileBrowserRoute() {
    val viewModel = koinViewModel<FileBrowserViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val accessLauncher =
        rememberFileAccessLauncher(
            onReturned = { reference ->
                viewModel.onUiEvent(FileBrowserUiEvent.FileAccessReturned(reference))
            },
            onError = { message -> viewModel.onUiEvent(FileBrowserUiEvent.FileAccessError(message)) }
        )

    FilePickerBackHandler(
        onBack = { viewModel.onUiEvent(FileBrowserUiEvent.BackClicked) }
    )

    DisposableEffect(viewModel) {
        onDispose(viewModel::dismissSessionIfActive)
    }

    FileBrowserScreen(
        uiState = uiState,
        onUiEvent = { event ->
            when (event) {
                FileBrowserUiEvent.GrantFileAccessClicked -> accessLauncher.launch()
                else -> viewModel.onUiEvent(event)
            }
        }
    )
}
