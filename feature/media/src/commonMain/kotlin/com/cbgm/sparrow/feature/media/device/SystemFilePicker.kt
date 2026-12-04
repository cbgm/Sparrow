package com.cbgm.sparrow.feature.media.device

import androidx.compose.runtime.Composable

/** Opens the platform's own file picker, which grants access to exactly the files the user chooses. */
interface SystemFilePickerLauncher {
    fun launch()
}

/**
 * [onPicked] gets the references of the chosen files ([PickedFileDataSource][com.cbgm.sparrow.feature.media.data.datasource.PickedFileDataSource]
 * reads them), or an empty list when the user closed the picker.
 */
@Composable
expect fun rememberSystemFilePickerLauncher(
    allowsMultiple: Boolean,
    onPicked: (List<String>) -> Unit,
    onError: (String) -> Unit
): SystemFilePickerLauncher
