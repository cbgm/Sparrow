package com.cbgm.sparrow.feature.contacts.presentation.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.error.userFacingError
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.navigation.requireRouteArgument
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.contacts.domain.usecase.LinkAddedPhoneBookContactUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveContactDetailsContextUseCase
import com.cbgm.sparrow.feature.contacts.presentation.details.mapper.toContactDetailsUiState
import com.cbgm.sparrow.feature.contacts.presentation.details.mapper.withVerificationState
import com.cbgm.sparrow.feature.contacts.presentation.details.model.ContactDetailsUiEvent
import com.cbgm.sparrow.feature.contacts.presentation.details.model.ContactDetailsUiState
import com.cbgm.sparrow.feature.identity.domain.usecase.VerifyRemoteIdentityUseCase
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_contacts_error_contact_load_failed
import com.cbgm.sparrow.resources.feature_contacts_error_verify_failed
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ContactDetailsViewModel(
    savedStateHandle: SavedStateHandle,
    private val observeContactDetailsContext: ObserveContactDetailsContextUseCase,
    private val verifyContact: VerifyRemoteIdentityUseCase,
    private val linkAddedPhoneBookContact: LinkAddedPhoneBookContactUseCase
) : BaseViewModel() {
    private val contactId =
        savedStateHandle.requireRouteArgument<String>(AppRoute.ContactDetails::contactId.name)
    private val conversationId =
        savedStateHandle.requireRouteArgument<String>(AppRoute.ContactDetails::conversationId.name)
    private val reloadRevision = MutableStateFlow(0)
    private val verificationState = MutableStateFlow(VerificationActionState())

    val uiState: StateFlow<ContactDetailsUiState> =
        combine(
            observeContactDetails(),
            verificationState
        ) { details, verification ->
            details.withVerificationState(
                isSaving = verification.isSaving,
                errorMessage = verification.errorMessage
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = ContactDetailsUiState.Loading
        )

    fun onUiEvent(event: ContactDetailsUiEvent) {
        when (event) {
            ContactDetailsUiEvent.BackClicked -> navigator.popBackStack()
            ContactDetailsUiEvent.RetryClicked -> reload()
            ContactDetailsUiEvent.ConfirmVerificationClicked -> confirmVerification()
            ContactDetailsUiEvent.MediaAndFilesClicked ->
                navigator.navigateTo(AppRoute.AttachmentManagement(conversationId))
            is ContactDetailsUiEvent.AddedToPhoneBook -> onAddedToPhoneBook(event.phoneNumber)
            ContactDetailsUiEvent.ShareContactClicked,
            ContactDetailsUiEvent.VerifyIdentityClicked,
            ContactDetailsUiEvent.VerificationBackClicked,
            ContactDetailsUiEvent.AddToPhoneBookClicked -> Unit
        }
    }

    private fun observeContactDetails(): Flow<ContactDetailsUiState> =
        reloadRevision.flatMapLatest {
            observeContactDetailsContext(contactId)
                .map { context ->
                    context.contact?.toContactDetailsUiState(
                        safetyNumber = context.safetyNumber
                    ) ?: ContactDetailsUiState.NotFound
                }.onStart {
                    emit(ContactDetailsUiState.Loading)
                }.catch { error ->
                    emit(
                        ContactDetailsUiState.Error(
                            message = userFacingError(
                                "ContactDetailsViewModel",
                                error,
                                Res.string.feature_contacts_error_contact_load_failed
                            )
                        )
                    )
                }
        }

    private fun reload() {
        verificationState.value = VerificationActionState()
        reloadRevision.update { revision -> revision + 1 }
    }

    // The contact details observe the database, so the linked name shows up without a reload.
    private fun onAddedToPhoneBook(phoneNumber: String) {
        viewModelScope.launch {
            linkAddedPhoneBookContact(contactId, phoneNumber)
                .onFailure { error ->
                    SparrowLog.error("ContactDetailsViewModel", "Linking the new phone book entry failed", error)
                }
        }
    }

    private fun confirmVerification() {
        val current = uiState.value as? ContactDetailsUiState.Content ?: return
        if (current.contact.sparrowIdentity?.verifiedByMe == true) return
        if (!current.canVerify || verificationState.value.isSaving) return

        verificationState.value = VerificationActionState(isSaving = true)

        viewModelScope.launch {
            verifyContact(contactId)
                .onSuccess {
                    verificationState.value = VerificationActionState()
                    reloadRevision.update { revision -> revision + 1 }
                }.onFailure { error ->
                    verificationState.value =
                        VerificationActionState(
                            errorMessage = userFacingError(
                                "ContactDetailsViewModel",
                                error,
                                Res.string.feature_contacts_error_verify_failed
                            )
                        )
                }
        }
    }

    private data class VerificationActionState(
        val isSaving: Boolean = false,
        val errorMessage: String? = null
    )
}
