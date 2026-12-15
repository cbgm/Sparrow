package com.cbgm.sparrow.feature.contacts.presentation.overview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.feature.contacts.device.rememberDeviceContactInsertLauncher
import com.cbgm.sparrow.feature.contacts.device.rememberDeviceContactsPermissionRequest
import com.cbgm.sparrow.feature.contacts.presentation.overview.components.RemoveContactDialog
import com.cbgm.sparrow.feature.contacts.presentation.overview.model.ContactsEffect
import com.cbgm.sparrow.feature.contacts.presentation.overview.model.ContactsScreenMode
import com.cbgm.sparrow.feature.contacts.presentation.overview.model.ContactsUiEvent
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ContactsRoute(
    onEffect: (ContactsEffect) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ContactsViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ContactsEffect.ShowError -> viewModel.reportError(effect.message)
                else -> onEffect(effect)
            }
        }
    }

    val requestDeviceContactsPermission =
        rememberDeviceContactsPermissionRequest(
            onPermissionGranted = {
                viewModel.onUiEvent(ContactsUiEvent.ImportDeviceContacts)
            },
            onPermissionDenied = {
                viewModel.onUiEvent(ContactsUiEvent.DeviceContactsPermissionDenied)
            }
        )

    LaunchedEffect(Unit) {
        requestDeviceContactsPermission()
    }

    var addingContactId by rememberSaveable { mutableStateOf<String?>(null) }
    val addToPhoneBook =
        rememberDeviceContactInsertLauncher(
            onContactInserted = { phoneNumber ->
                addingContactId?.let { contactId ->
                    viewModel.onUiEvent(ContactsUiEvent.AddedToPhoneBook(contactId, phoneNumber))
                }
                addingContactId = null
            }
        )
    var pendingRemoval by remember { mutableStateOf<ContactsUiEvent.RemoveClicked?>(null) }

    ContactsScreen(
        uiState = uiState,
        mode = ContactsScreenMode.Overview(searchQuery = uiState.searchQuery),
        onUiEvent = { event ->
            when (event) {
                ContactsUiEvent.ImportDeviceContacts -> requestDeviceContactsPermission()
                is ContactsUiEvent.AddToPhoneBookClicked -> {
                    addingContactId = event.contactId
                    addToPhoneBook(event.phoneNumber)
                }
                is ContactsUiEvent.RemoveClicked -> pendingRemoval = event
                else -> viewModel.onUiEvent(event)
            }
        },
        modifier = modifier
    )

    RemoveContactDialog(
        isVisible = pendingRemoval != null,
        contactName = pendingRemoval?.contactName,
        onConfirm = {
            pendingRemoval?.let { removal -> viewModel.onUiEvent(ContactsUiEvent.RemoveConfirmed(removal.contactId)) }
            pendingRemoval = null
        },
        onDismiss = { pendingRemoval = null }
    )
}
