package com.cbgm.sparrow.feature.media.presentation.filepicker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.feature.media.device.rememberSystemFilePickerLauncher
import com.cbgm.sparrow.feature.media.presentation.filepicker.model.SystemFilePickerUiEvent
import org.koin.compose.viewmodel.koinViewModel

/** Opens the system file picker once; this screen only shows while the chosen files are read, or why that failed. */
@Composable
fun SystemFilePickerRoute() {
    val viewModel = koinViewModel<SystemFilePickerViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val picker =
        rememberSystemFilePickerLauncher(
            allowsMultiple = uiState.allowsMultiple,
            onPicked = { references -> viewModel.onUiEvent(SystemFilePickerUiEvent.FilesPicked(references)) },
            onError = { message -> viewModel.onUiEvent(SystemFilePickerUiEvent.PickerFailed(message)) }
        )
    var pickerOpened by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(picker) {
        if (!pickerOpened && uiState.errorMessage == null) {
            pickerOpened = true
            picker.launch()
        }
    }

    // Runs only while this screen is shown, so it never pops a lock screen that covers it.
    LaunchedEffect(uiState.isFinished) {
        if (uiState.isFinished) viewModel.onUiEvent(SystemFilePickerUiEvent.Finished)
    }

    SystemFilePickerScreen(
        uiState = uiState,
        onUiEvent = { event ->
            viewModel.onUiEvent(event)
            if (event == SystemFilePickerUiEvent.ChooseClicked) picker.launch()
        }
    )
}
