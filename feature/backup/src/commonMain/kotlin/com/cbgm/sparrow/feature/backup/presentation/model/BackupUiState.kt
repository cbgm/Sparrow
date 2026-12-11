package com.cbgm.sparrow.feature.backup.presentation.model

data class BackupUiState(
    val lastBackupAtEpochMilliseconds: Long? = null,
    val conversationCount: Int? = null,
    val attachmentBytes: Long? = null,
    val includeMessages: Boolean = true,
    val includeAttachments: Boolean = false,
    val showPasswordDialog: Boolean = false,
    val password: String = "",
    val passwordRepeat: String = "",
    /** Raised by one each time the system file picker has to open. */
    val destinationRequest: Int = 0,
    val isCreating: Boolean = false,
    val result: BackupResultUi? = null
) {
    val canConfirmPassword: Boolean
        get() = password.length >= MIN_PASSWORD_LENGTH && password == passwordRepeat

    private companion object {
        const val MIN_PASSWORD_LENGTH = 12
    }
}

enum class BackupResultUi { CREATED, FAILED }
