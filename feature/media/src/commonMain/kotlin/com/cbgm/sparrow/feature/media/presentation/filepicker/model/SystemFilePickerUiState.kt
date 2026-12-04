package com.cbgm.sparrow.feature.media.presentation.filepicker.model

/**
 * The system file picker is open, or the chosen files are being read ([isReading]). [isFinished]: the session has its
 * result; the screen closes itself once it is on top again (the app lock may cover it after the picker returned).
 */
data class SystemFilePickerUiState(
    val allowsMultiple: Boolean = false,
    val isReading: Boolean = false,
    val isFinished: Boolean = false,
    val errorMessage: String? = null
)
