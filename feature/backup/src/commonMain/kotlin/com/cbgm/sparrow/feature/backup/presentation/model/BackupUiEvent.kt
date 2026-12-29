package com.cbgm.sparrow.feature.backup.presentation.model

sealed interface BackupUiEvent {
    data object BackClicked : BackupUiEvent

    data class MessagesToggled(
        val included: Boolean
    ) : BackupUiEvent

    data class AttachmentsToggled(
        val included: Boolean
    ) : BackupUiEvent

    data object CreateClicked : BackupUiEvent

    data object ShareClicked : BackupUiEvent

    data class PasswordChanged(
        val password: String
    ) : BackupUiEvent

    data class PasswordRepeatChanged(
        val password: String
    ) : BackupUiEvent

    data object PasswordDismissed : BackupUiEvent

    data object PasswordConfirmed : BackupUiEvent

    /** The file picker closed; [destination] is null when nothing was picked. */
    data class DestinationChosen(
        val destination: String?
    ) : BackupUiEvent

    /** The share sheet for [BackupUiState.sharedBackup] closed. */
    data object ShareClosed : BackupUiEvent

    data object ResultDismissed : BackupUiEvent
}
