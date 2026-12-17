package com.cbgm.sparrow.feature.contacts.presentation.overview

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.error.userFacingError
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.contacts.domain.usecase.DeleteContactUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ImportDeviceContactsUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.LinkAddedPhoneBookContactUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveContactsUseCase
import com.cbgm.sparrow.feature.contacts.presentation.overview.mapper.toContactsUiState
import com.cbgm.sparrow.feature.contacts.presentation.overview.model.ContactsEffect
import com.cbgm.sparrow.feature.contacts.presentation.overview.model.ContactsUiEvent
import com.cbgm.sparrow.feature.contacts.presentation.overview.model.ContactsUiState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_contacts_error_load_failed
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ContactsViewModel(
    savedStateHandle: SavedStateHandle,
    observeContacts: ObserveContactsUseCase,
    private val importDeviceContacts: ImportDeviceContactsUseCase,
    private val linkAddedPhoneBookContact: LinkAddedPhoneBookContactUseCase,
    private val deleteContact: DeleteContactUseCase
) : BaseViewModel() {
    private val searchQuery = savedStateHandle.getMutableStateFlow(SEARCH_QUERY_KEY, "")

    private val _effects = Channel<ContactsEffect>(capacity = Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    val uiState: StateFlow<ContactsUiState> =
        combine(
            observeContacts.listed(),
            searchQuery
        ) { contacts, query ->
            contacts.toContactsUiState(query)
        }.catch { error ->
            reportError(userFacingError("ContactsViewModel", error, Res.string.feature_contacts_error_load_failed))
            emit(ContactsUiState.Error(userFacingError("ContactsViewModel", error, Res.string.feature_contacts_error_load_failed), searchQuery.value))
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = ContactsUiState.Loading()
        )

    fun onUiEvent(event: ContactsUiEvent) {
        when (event) {
            is ContactsUiEvent.SearchQueryChanged -> searchQuery.value = event.query
            ContactsUiEvent.ImportDeviceContacts -> importContacts()
            ContactsUiEvent.DeviceContactsPermissionDenied -> showPermissionDenied()
            ContactsUiEvent.BackClicked -> emitEffect(ContactsEffect.BackRequested)
            ContactsUiEvent.ImportContactClicked -> emitEffect(ContactsEffect.ImportContactRequested)
            ContactsUiEvent.CreateGroupClicked -> emitEffect(ContactsEffect.CreateGroupRequested)
            ContactsUiEvent.NotesClicked -> emitEffect(ContactsEffect.NotesRequested)
            is ContactsUiEvent.ContactClicked -> {
                emitEffect(
                    ContactsEffect.ContactSelected(
                        contactId = event.contactId,
                        contactName = event.contactName
                    )
                )
            }
            is ContactsUiEvent.AddedToPhoneBook -> linkPhoneBookEntry(event.contactId, event.phoneNumber)
            is ContactsUiEvent.RemoveConfirmed -> removeContact(event.contactId)
            is ContactsUiEvent.AddToPhoneBookClicked,
            is ContactsUiEvent.RemoveClicked,
            is ContactsUiEvent.SelectionTitleChanged,
            is ContactsUiEvent.ContactSelectionToggled,
            ContactsUiEvent.SelectionConfirmed -> Unit
        }
    }

    fun reportError(message: String) = SparrowLog.error("ContactsViewModel", message)

    private fun importContacts() {
        viewModelScope.launch {
            importDeviceContacts()
                .onFailure { error ->
                    SparrowLog.error("ContactsViewModel", "Failed to import contacts", error)
                }
        }
    }

    // The list observes the database, so a linked name or a removed row shows up on its own.
    private fun linkPhoneBookEntry(contactId: String, phoneNumber: String) {
        viewModelScope.launch {
            linkAddedPhoneBookContact(contactId, phoneNumber)
                .onFailure { error ->
                    SparrowLog.error("ContactsViewModel", "Linking the new phone book entry failed", error)
                }
        }
    }

    private fun removeContact(contactId: String) {
        viewModelScope.launch {
            deleteContact(contactId)
                .onFailure { error ->
                    SparrowLog.error("ContactsViewModel", "Removing the contact failed", error)
                }
        }
    }

    private fun showPermissionDenied() {
        SparrowLog.error("ContactsViewModel", "Contacts permission is required to import device contacts.")
    }

    private fun emitEffect(effect: ContactsEffect) {
        _effects.trySend(effect)
    }

    private companion object {
        const val SEARCH_QUERY_KEY = "searchQuery"
    }
}
