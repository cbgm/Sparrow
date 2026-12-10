package com.cbgm.sparrow.feature.backup.presentation

import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.feature.backup.domain.model.BackupContent
import com.cbgm.sparrow.feature.backup.domain.usecase.CreateBackupUseCase
import com.cbgm.sparrow.feature.backup.domain.usecase.LoadBackupOverviewUseCase
import com.cbgm.sparrow.feature.backup.domain.usecase.ObserveLastBackupUseCase
import com.cbgm.sparrow.feature.backup.presentation.model.BackupResultUi
import com.cbgm.sparrow.feature.backup.presentation.model.BackupUiEvent
import com.cbgm.sparrow.feature.backup.presentation.model.BackupUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BackupViewModel(
    observeLastBackup: ObserveLastBackupUseCase,
    private val loadBackupOverview: LoadBackupOverviewUseCase,
    private val createBackup: CreateBackupUseCase
) : BaseViewModel() {
    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    /** Kept only between the password dialog and the file picker, then wiped. */
    private var pendingPassword: CharArray? = null

    init {
        viewModelScope.launch {
            observeLastBackup().collect { last ->
                _uiState.update { state -> state.copy(lastBackupAtEpochMilliseconds = last?.createdAtEpochMilliseconds) }
            }
        }
        refreshOverview()
    }

    fun onUiEvent(event: BackupUiEvent) {
        when (event) {
            BackupUiEvent.BackClicked -> navigator.popBackStack()
            is BackupUiEvent.MessagesToggled -> _uiState.update { state ->
                state.copy(includeMessages = event.included, includeAttachments = state.includeAttachments && event.included)
            }
            is BackupUiEvent.AttachmentsToggled -> _uiState.update { state ->
                state.copy(includeAttachments = event.included && state.includeMessages)
            }
            BackupUiEvent.CreateClicked -> _uiState.update { state -> state.copy(showPasswordDialog = true, result = null) }
            is BackupUiEvent.PasswordChanged -> _uiState.update { state -> state.copy(password = event.password) }
            is BackupUiEvent.PasswordRepeatChanged -> _uiState.update { state -> state.copy(passwordRepeat = event.password) }
            BackupUiEvent.PasswordDismissed -> closePasswordDialog()
            BackupUiEvent.PasswordConfirmed -> confirmPassword()
            is BackupUiEvent.DestinationChosen -> create(event.destination)
            BackupUiEvent.ResultDismissed -> _uiState.update { state -> state.copy(result = null) }
        }
    }

    override fun onCleared() {
        wipePendingPassword()
    }

    private fun refreshOverview() {
        viewModelScope.launch {
            loadBackupOverview().onSuccess { overview ->
                _uiState.update { state ->
                    state.copy(conversationCount = overview.conversationCount, attachmentBytes = overview.attachmentBytes)
                }
            }
        }
    }

    private fun confirmPassword() {
        val state = _uiState.value
        if (!state.canConfirmPassword) return
        wipePendingPassword()
        pendingPassword = state.password.toCharArray()
        _uiState.update { current ->
            current.copy(
                showPasswordDialog = false,
                password = "",
                passwordRepeat = "",
                destinationRequest = current.destinationRequest + 1
            )
        }
    }

    private fun closePasswordDialog() {
        _uiState.update { state -> state.copy(showPasswordDialog = false, password = "", passwordRepeat = "") }
    }

    private fun create(destination: String?) {
        val password = pendingPassword
        pendingPassword = null
        if (destination == null || password == null || _uiState.value.isCreating) {
            password?.fill('\u0000')
            return
        }
        val content = _uiState.value.let { state -> BackupContent(state.includeMessages, state.includeAttachments) }
        _uiState.update { state -> state.copy(isCreating = true, result = null) }
        viewModelScope.launch {
            val result = try {
                createBackup(content, password, destination)
            } finally {
                password.fill('\u0000')
            }
            _uiState.update { state ->
                state.copy(isCreating = false, result = if (result.isSuccess) BackupResultUi.CREATED else BackupResultUi.FAILED)
            }
        }
    }

    private fun wipePendingPassword() {
        pendingPassword?.fill('\u0000')
        pendingPassword = null
    }
}
