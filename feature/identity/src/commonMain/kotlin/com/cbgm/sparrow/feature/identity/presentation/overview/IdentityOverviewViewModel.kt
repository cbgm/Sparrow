package com.cbgm.sparrow.feature.identity.presentation.overview

import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.extensions.toFingerprint
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.flatMap
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.avatar.domain.model.AvatarEditResult
import com.cbgm.sparrow.feature.avatar.domain.usecase.ConsumeAvatarEditResultUseCase
import com.cbgm.sparrow.feature.identity.domain.model.PhoneNumberBindingStatus
import com.cbgm.sparrow.feature.identity.domain.usecase.ClaimPhoneNumberUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetIdentityBackupStatusUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalPhoneNumberUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetPublicIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObserveLocalProfilePictureUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObservePhoneNumberBindingUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ObservePhoneVerificationLimitReachedUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.RemoveLocalProfilePictureUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.SetLocalProfilePictureUseCase
import com.cbgm.sparrow.feature.identity.presentation.backup.mapper.toUi
import com.cbgm.sparrow.feature.identity.presentation.backup.model.BackupStateUi
import com.cbgm.sparrow.feature.identity.presentation.overview.mapper.toUi
import com.cbgm.sparrow.feature.identity.presentation.overview.model.IdentityOverviewUiEvent
import com.cbgm.sparrow.feature.identity.presentation.overview.model.IdentityOverviewUiState
import com.cbgm.sparrow.feature.identity.presentation.overview.profile.IdentityProfilePictureUiState
import com.cbgm.sparrow.feature.identity.presentation.verification.model.PhoneVerificationResultUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_identity_overview_load_failed
import com.cbgm.sparrow.resources.feature_identity_picture_remove_failed
import com.cbgm.sparrow.resources.feature_identity_picture_save_failed
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

class IdentityOverviewViewModel(
    private val getPublicIdentity: GetPublicIdentityUseCase,
    private val getLocalPhoneNumber: GetLocalPhoneNumberUseCase,
    private val getBackupStatus: GetIdentityBackupStatusUseCase,
    private val observeLocalProfilePicture: ObserveLocalProfilePictureUseCase,
    private val consumeAvatarEditResult: ConsumeAvatarEditResultUseCase,
    private val setLocalProfilePicture: SetLocalProfilePictureUseCase,
    private val removeLocalProfilePicture: RemoveLocalProfilePictureUseCase,
    private val observePhoneVerificationLimitReached: ObservePhoneVerificationLimitReachedUseCase,
    private val observePhoneNumberBinding: ObservePhoneNumberBindingUseCase,
    private val claimPhoneNumber: ClaimPhoneNumberUseCase
) : BaseViewModel() {
    private val _uiState = MutableStateFlow<IdentityOverviewUiState>(IdentityOverviewUiState.Loading)
    val uiState = _uiState.asStateFlow()
    private var backupStatus = BackupStateUi.NOT_BACKED_UP
    private var loadJob: Job? = null
    private var backupJob: Job? = null

    private var pictureState = IdentityProfilePictureUiState()
    private var pictureJob: Job? = null
    private var phoneVerificationLimitReached = false
    private var phoneNeedsVerification = false

    private val _phoneToVerify = MutableStateFlow<String?>(null)

    /** The number the verification dialog verifies while it is open. */
    val phoneToVerify: StateFlow<String?> = _phoneToVerify.asStateFlow()

    init {
        observePhoneVerificationLimit()
        observePhoneBinding()
        observePicture()
        refreshBackupStatus()
        load()
    }

    fun onUiEvent(event: IdentityOverviewUiEvent) {
        when (event) {
            IdentityOverviewUiEvent.RetryClicked -> {
                observePicture()
                refreshBackupStatus()
                load()
            }
            IdentityOverviewUiEvent.ShareIdentityClicked -> navigator.navigateTo(AppRoute.ShareIdentity)
            IdentityOverviewUiEvent.OpenKeysClicked -> navigator.navigateTo(AppRoute.IdentityKeys)
            IdentityOverviewUiEvent.OpenBackupClicked -> navigator.navigateTo(AppRoute.IdentityBackup)
            IdentityOverviewUiEvent.VerifyPhoneClicked ->
                (_uiState.value as? IdentityOverviewUiState.Ready)?.let { ready -> _phoneToVerify.value = ready.localPhoneNumber }
        }
    }

    /** The verification only keeps its proof in memory; the claim right after takes it to this network's Control Planes. */
    fun onPhoneVerification(result: PhoneVerificationResultUi) {
        _phoneToVerify.value = null
        if (result == PhoneVerificationResultUi.Verified) claimPhoneNumber()
    }

    private fun observePhoneBinding() {
        viewModelScope.launch {
            observePhoneNumberBinding().collect { status ->
                phoneNeedsVerification = status == PhoneNumberBindingStatus.NEEDS_VERIFICATION
                _uiState.update { state ->
                    if (state is IdentityOverviewUiState.Ready) state.copy(phoneNeedsVerification = phoneNeedsVerification) else state
                }
            }
        }
    }

    private fun observePhoneVerificationLimit() {
        viewModelScope.launch {
            observePhoneVerificationLimitReached().collect { reached ->
                phoneVerificationLimitReached = reached
                _uiState.update { state ->
                    if (state is IdentityOverviewUiState.Ready) state.copy(phoneVerificationLimitReached = reached) else state
                }
            }
        }
    }

    private fun observePhoneVerificationLimit() {
        viewModelScope.launch {
            observePhoneVerificationLimitReached().collect { reached ->
                phoneVerificationLimitReached = reached
                _uiState.update { state ->
                    if (state is IdentityOverviewUiState.Ready) state.copy(phoneVerificationLimitReached = reached) else state
                }
            }
        }
    }

    private fun observePicture() {
        if (pictureJob?.isActive == true) return
        pictureJob = viewModelScope.launch {
            observeLocalProfilePicture()
                .catch { showFailure() }
                .collect { picture -> updatePicture(picture.toUi(pictureState.isSaving)) }
        }
    }

    fun savePicture(result: AvatarEditResult) {
        if (pictureState.isSaving) return
        updatePicture(pictureState.copy(isSaving = true))
        viewModelScope.launch {
            try {
                safeSuspendCall(logFailure = false) {
                    consumeAvatarEditResult(result).flatMap { bytes -> setLocalProfilePicture(bytes) }
                }.flatMap { it }.onFailure {
                    SparrowLog.showError(getString(Res.string.feature_identity_picture_save_failed))
                }
            } finally {
                updatePicture(pictureState.copy(isSaving = false))
            }
        }
    }

    fun removePicture() {
        if (pictureState.isSaving) return
        updatePicture(pictureState.copy(isSaving = true))
        viewModelScope.launch {
            try {
                safeSuspendCall(logFailure = false) { removeLocalProfilePicture() }
                    .flatMap { it }.onFailure {
                        SparrowLog.showError(getString(Res.string.feature_identity_picture_remove_failed))
                    }
            } finally {
                updatePicture(pictureState.copy(isSaving = false))
            }
        }
    }

    private fun updatePicture(picture: IdentityProfilePictureUiState) {
        pictureState = picture
        _uiState.update { state ->
            if (state is IdentityOverviewUiState.Ready) state.copy(profilePicture = picture) else state
        }
    }

    fun refreshBackupStatus() {
        if (backupJob?.isActive == true) return
        backupJob = viewModelScope.launch {
            getBackupStatus().onSuccess { status ->
                backupStatus = status.toUi()
                _uiState.update { state ->
                    if (state is IdentityOverviewUiState.Ready) {
                        state.copy(backupStatus = backupStatus)
                    } else {
                        state
                    }
                }
            }.onFailure { showFailure() }
        }
    }

    private fun load() {
        if (loadJob?.isActive == true) return
        _uiState.value = IdentityOverviewUiState.Loading
        loadJob = viewModelScope.launch {
            val phone = getLocalPhoneNumber().getOrElse {
                loadFailed()
                return@launch
            }
            val identity = getPublicIdentity().getOrElse {
                loadFailed()
                return@launch
            }
            if (phone.isNullOrBlank() || identity == null) {
                loadFailed()
                return@launch
            }
            _uiState.value =
                IdentityOverviewUiState.Ready(
                    localPhoneNumber = phone,
                    signingFingerprint = identity.signingPublicKey.toFingerprint(),
                    phoneVerificationLimitReached = phoneVerificationLimitReached,
                    phoneNeedsVerification = phoneNeedsVerification,
                    backupStatus = backupStatus,
                    profilePicture = pictureState
                )
        }
    }

    private suspend fun loadFailed() {
        _uiState.value = IdentityOverviewUiState.Error
        showFailure()
    }

    private suspend fun showFailure() {
        SparrowLog.showError(getString(Res.string.feature_identity_overview_load_failed))
    }
}
