package com.cbgm.sparrow.feature.media.presentation.filepicker.model

sealed interface SystemFilePickerUiEvent {
    /** The system file picker closed with these files; none when the user cancelled it. */
    data class FilesPicked(
        val references: List<String>
    ) : SystemFilePickerUiEvent

    data class PickerFailed(
        val message: String
    ) : SystemFilePickerUiEvent

    data object CloseClicked : SystemFilePickerUiEvent

    /** Opens the system file picker again (for example after it was cancelled by the system). */
    data object ChooseClicked : SystemFilePickerUiEvent

    /** The screen is on top again with a finished session: leave it. */
    data object Finished : SystemFilePickerUiEvent
}
