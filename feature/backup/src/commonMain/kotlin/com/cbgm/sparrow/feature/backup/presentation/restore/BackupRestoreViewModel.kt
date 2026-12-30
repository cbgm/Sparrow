package com.cbgm.sparrow.feature.backup.presentation.restore

import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.backup.domain.model.BackupFromNewerAppException
import com.cbgm.sparrow.feature.backup.domain.model.BackupFromOlderAppException
import com.cbgm.sparrow.feature.backup.domain.model.OpenedBackup
import com.cbgm.sparrow.feature.backup.domain.usecase.OpenBackupForRestoreUseCase
import com.cbgm.sparrow.feature.backup.domain.usecase.RestoreBackupDataUseCase
import com.cbgm.sparrow.feature.backup.presentation.restore.model.BackupRestoreStageUi
import com.cbgm.sparrow.feature.backup.presentation.restore.model.BackupRestoreUiEvent
import com.cbgm.sparrow.feature.backup.presentation.restore.model.BackupRestoreUiState
import com.cbgm.sparrow.feature.identity.domain.usecase.NormalizeLocalPhoneNumberUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.restore.SaveRestoredIdentityUseCase
import com.cbgm.sparrow.feature.identity.presentation.verification.model.PhoneVerificationResultUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_backup_newer_app
import com.cbgm.sparrow.resources.feature_backup_restore_data_failed
import com.cbgm.sparrow.resources.feature_backup_restore_failed
import com.cbgm.sparrow.resources.feature_backup_restore_invalid_phone
import com.cbgm.sparrow.resources.feature_backup_restore_older_app
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * Restore from a backup document, shown on top of the onboarding screen: pick it, enter its password, verify the
 * phone number, then store the identity and, for a full backup, everything else before the app starts again. The number
 * and name come from the backup; only an older backup without them needs the ones typed on the phone page.
 */
class BackupRestoreViewModel(
    private val normalizePhoneNumber: NormalizeLocalPhoneNumberUseCase,
    private val openBackup: OpenBackupForRestoreUseCase,
    private val saveRestoredIdentity: SaveRestoredIdentityUseCase,
    private val restoreBackupData: RestoreBackupDataUseCase
) : BaseViewModel() {
    private val _uiState = MutableStateFlow(BackupRestoreUiState())
    val uiState = _uiState.asStateFlow()

    // The number waiting for SMS verification; the backup is stored once it is verified.
    private val _phoneToVerify = MutableStateFlow<String?>(null)
    val phoneToVerify = _phoneToVerify.asStateFlow()
    private var document: String? = null
    private var backup: OpenedBackup? = null

    // A full backup is read a second time after the verification, so its password is kept until then.
    private var password: CharArray? = null
    private var phoneNumber = ""
    private var name = ""

    fun onUiEvent(event: BackupRestoreUiEvent) {
        when (event) {
            is BackupRestoreUiEvent.PasswordChanged -> changePassword(event.value)
            BackupRestoreUiEvent.ConfirmClicked -> confirm()
            BackupRestoreUiEvent.DismissClicked -> dismissPasswordEntry()
        }
    }

    /**
     * Starts with what is typed on the phone page, possibly nothing, which only an older backup without its owner
     * needs; the system file picker opens next.
     */
    fun start(phoneNumber: String, name: String) {
        if (_uiState.value.stage != BackupRestoreStageUi.IDLE) return
        this@BackupRestoreViewModel.phoneNumber = phoneNumber
        this@BackupRestoreViewModel.name = name
        _uiState.value = BackupRestoreUiState(stage = BackupRestoreStageUi.SELECTING)
    }

    /** The document the system file picker returned, or null when the user backed out. */
    fun onDocumentPicked(document: String?) {
        if (_uiState.value.stage != BackupRestoreStageUi.SELECTING) return
        if (document == null) {
            dismiss()
            return
        }
        this.document = document
        _uiState.value = BackupRestoreUiState(stage = BackupRestoreStageUi.PASSWORD)
    }

    // The backup is only opened and checked here; it is stored after the phone was verified.
    private fun confirm() {
        val state = _uiState.value
        if (!state.canConfirm) return
        val document = document ?: return
        val password = state.password.toCharArray()
        _uiState.value = BackupRestoreUiState(stage = BackupRestoreStageUi.RESTORING)
        viewModelScope.launch {
            openBackup(document, password).onSuccess { read ->
                // The backup's own number and name; the typed ones only for an older backup without them.
                val owner = read.owner
                val verifiedNumber = normalizePhoneNumber(owner?.phoneNumber ?: phoneNumber).getOrNull()
                if (verifiedNumber == null) {
                    read.keys.wipe()
                    password.fill('\u0000')
                    dismiss()
                    report(Res.string.feature_backup_restore_invalid_phone)
                    return@onSuccess
                }
                phoneNumber = verifiedNumber
                name = owner?.name?.takeIf(String::isNotBlank) ?: name
                backup = read
                if (read is OpenedBackup.Full) this@BackupRestoreViewModel.password = password else password.fill('\u0000')
                _uiState.value = BackupRestoreUiState(stage = BackupRestoreStageUi.VERIFYING)
                _phoneToVerify.value = phoneNumber
            }.onFailure { error ->
                password.fill('\u0000')
                _uiState.value = BackupRestoreUiState(stage = BackupRestoreStageUi.PASSWORD)
                report(openFailureMessage(error))
            }
        }
    }

    private fun openFailureMessage(error: Throwable): StringResource =
        when (error) {
            is BackupFromNewerAppException -> Res.string.base_backup_newer_app
            is BackupFromOlderAppException -> Res.string.feature_backup_restore_older_app
            else -> Res.string.feature_backup_restore_failed
        }

    fun onPhoneVerification(result: PhoneVerificationResultUi) {
        _phoneToVerify.value = null
        if (_uiState.value.stage != BackupRestoreStageUi.VERIFYING) return
        when (result) {
            PhoneVerificationResultUi.Verified -> viewModelScope.launch { restore() }
            PhoneVerificationResultUi.Cancelled -> dismiss()
        }
    }

    private suspend fun restore() {
        val backup = backup ?: return
        this.backup = null
        saveRestoredIdentity(backup.keys, phoneNumber, name).onSuccess {
            if (backup is OpenedBackup.Full) restoreData(backup) else complete()
        }.onFailure {
            dismiss()
            report(Res.string.feature_backup_restore_failed)
        }
    }

    // On success the app starts again with the restored database, so this view model does not see the end.
    private suspend fun restoreData(backup: OpenedBackup.Full) {
        val document = document ?: return complete()
        val password = password ?: return complete()
        _uiState.value = BackupRestoreUiState(
            stage = BackupRestoreStageUi.RESTORING_DATA,
            conversationCount = backup.conversationCount
        )
        restoreBackupData(document, password) { percent ->
            _uiState.update { state -> state.copy(progressPercent = percent) }
        }.onFailure {
            // The identity is stored; the user carries on with it, without the chats.
            complete()
            report(Res.string.feature_backup_restore_data_failed)
        }
    }

    private fun complete() {
        clearSensitiveData()
        _uiState.value = BackupRestoreUiState(stage = BackupRestoreStageUi.COMPLETED)
    }

    /** Back to idle after the restore completed or was dismissed. */
    fun finish() {
        val stage = _uiState.value.stage
        if (stage != BackupRestoreStageUi.COMPLETED && stage != BackupRestoreStageUi.DISMISSED) return
        reset()
    }

    private fun changePassword(password: String) {
        if (_uiState.value.stage == BackupRestoreStageUi.PASSWORD) {
            _uiState.update { it.copy(password = password) }
        }
    }

    private fun dismissPasswordEntry() {
        if (_uiState.value.stage == BackupRestoreStageUi.PASSWORD) dismiss()
    }

    private fun dismiss() {
        clearSensitiveData()
        _uiState.value = BackupRestoreUiState(stage = BackupRestoreStageUi.DISMISSED)
    }

    private suspend fun report(resource: StringResource) {
        SparrowLog.showError(getString(resource))
    }

    private fun clearSensitiveData() {
        document = null
        backup?.keys?.wipe()
        backup = null
        password?.fill('\u0000')
        password = null
        phoneNumber = ""
        name = ""
    }

    private fun reset() {
        clearSensitiveData()
        _uiState.value = BackupRestoreUiState()
    }

    override fun onCleared() {
        reset()
    }
}
