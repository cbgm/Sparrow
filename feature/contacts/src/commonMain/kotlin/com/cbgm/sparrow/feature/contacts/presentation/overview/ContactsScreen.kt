package com.cbgm.sparrow.feature.contacts.presentation.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.SparrowLazyScaffold
import com.cbgm.sparrow.core.ui.component.SwipeActionTone
import com.cbgm.sparrow.core.ui.component.SwipeRevealAction
import com.cbgm.sparrow.core.ui.component.screenContentPadding
import com.cbgm.sparrow.core.ui.component.screenListPadding
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.contacts.presentation.overview.components.ContactSelectionCircle
import com.cbgm.sparrow.feature.contacts.presentation.overview.components.ContactStatus
import com.cbgm.sparrow.feature.contacts.presentation.overview.components.ContactsErrorContent
import com.cbgm.sparrow.feature.contacts.presentation.overview.components.ContactsFloatingActionButton
import com.cbgm.sparrow.feature.contacts.presentation.overview.components.CreateGroupListItem
import com.cbgm.sparrow.feature.contacts.presentation.overview.components.EmptyContactsContent
import com.cbgm.sparrow.feature.contacts.presentation.overview.components.GroupSelectionContactsTopBar
import com.cbgm.sparrow.feature.contacts.presentation.overview.components.ImportContactBottomSheet
import com.cbgm.sparrow.feature.contacts.presentation.overview.components.LoadingContactsContent
import com.cbgm.sparrow.feature.contacts.presentation.overview.components.MemberSelectionContactsTopBar
import com.cbgm.sparrow.feature.contacts.presentation.overview.components.NotesListItem
import com.cbgm.sparrow.feature.contacts.presentation.overview.components.OverviewContactsTopBar
import com.cbgm.sparrow.feature.contacts.presentation.overview.components.contactGroups
import com.cbgm.sparrow.feature.contacts.presentation.overview.model.ContactGroupUi
import com.cbgm.sparrow.feature.contacts.presentation.overview.model.ContactUi
import com.cbgm.sparrow.feature.contacts.presentation.overview.model.ContactsScreenMode
import com.cbgm.sparrow.feature.contacts.presentation.overview.model.ContactsUiEvent
import com.cbgm.sparrow.feature.contacts.presentation.overview.model.ContactsUiState
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_import_contact
import com.cbgm.sparrow.resources.feature_contacts_swipe_add_phonebook
import com.cbgm.sparrow.resources.feature_contacts_swipe_remove
import org.jetbrains.compose.resources.stringResource

@Composable
fun ContactsScreen(
    uiState: ContactsUiState,
    mode: ContactsScreenMode,
    onUiEvent: (ContactsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    onContactSelected: (ContactUi) -> Unit = {}
) {
    var showImportSheet by rememberSaveable {
        mutableStateOf(false)
    }

    // Updated without becoming an input to the contact-list composition.
    // Read the current mode only from click callbacks, not while drawing rows.
    val currentMode = rememberUpdatedState(mode)
    val currentEventHandler = rememberUpdatedState(onUiEvent)
    val currentContactHandler = rememberUpdatedState(onContactSelected)
    val dispatchEvent: (ContactsUiEvent) -> Unit = remember {
        { event -> currentEventHandler.value(event) }
    }
    val dispatchContact: (ContactUi) -> Unit = remember {
        { contact -> currentContactHandler.value(contact) }
    }
    val selectedIds = rememberUpdatedState(
        when (mode) {
            is ContactsScreenMode.GroupSelection -> mode.selectedContactIds
            is ContactsScreenMode.MemberSelection -> mode.selectedContactIds
            else -> emptySet()
        }
    )

    SparrowLazyScaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { containerColor ->
            when (mode) {
                is ContactsScreenMode.Overview,
                is ContactsScreenMode.AttachmentSelection -> {
                    OverviewContactsTopBar(
                        containerColor = containerColor,
                        searchQuery = mode.searchQuery,
                        onSearchQueryChanged = { query ->
                            onUiEvent(ContactsUiEvent.SearchQueryChanged(query))
                        },
                        onBack = { onUiEvent(ContactsUiEvent.BackClicked) }
                    )
                }

                is ContactsScreenMode.GroupSelection -> {
                    GroupSelectionContactsTopBar(
                        title = mode.title,
                        searchQuery = mode.searchQuery,
                        confirmEnabled = mode.confirmEnabled,
                        confirming = mode.confirming,
                        containerColor = containerColor,
                        onBack = { onUiEvent(ContactsUiEvent.BackClicked) },
                        onTitleChanged = { title ->
                            onUiEvent(ContactsUiEvent.SelectionTitleChanged(title))
                        },
                        onSearchQueryChanged = { query ->
                            onUiEvent(ContactsUiEvent.SearchQueryChanged(query))
                        },
                        onConfirmed = { onUiEvent(ContactsUiEvent.SelectionConfirmed) }
                    )
                }

                is ContactsScreenMode.MemberSelection -> {
                    MemberSelectionContactsTopBar(
                        title = mode.title,
                        searchQuery = mode.searchQuery,
                        confirmEnabled = mode.confirmEnabled,
                        confirming = mode.confirming,
                        containerColor = containerColor,
                        onBack = { onUiEvent(ContactsUiEvent.BackClicked) },
                        onSearchQueryChanged = { query ->
                            onUiEvent(ContactsUiEvent.SearchQueryChanged(query))
                        },
                        onConfirmed = { onUiEvent(ContactsUiEvent.SelectionConfirmed) }
                    )
                }
            }
        },
        floatingActionButton = {
            if (
                mode is ContactsScreenMode.Overview &&
                (uiState is ContactsUiState.Empty || uiState is ContactsUiState.Content)
            ) {
                ContactsFloatingActionButton(
                    onClick = {
                        showImportSheet = true
                    }
                )
            }
        }
    ) { innerPadding, listState ->

        Box(
            modifier = modifier
        ) {
            ContactsContent(
                uiState = uiState,
                isOverview = mode is ContactsScreenMode.Overview,
                listMode = mode.toListMode(),
                innerPadding = innerPadding,
                listState = listState,
                onUiEvent = dispatchEvent,
                onContactSelected = dispatchContact,
                currentMode = currentMode,
                selectedIds = selectedIds
            )
        }
    }

    if (showImportSheet && mode is ContactsScreenMode.Overview) {
        ImportContactBottomSheet(
            onDismiss = {
                showImportSheet = false
            },
            onImportContact = {
                showImportSheet = false
                onUiEvent(ContactsUiEvent.ImportContactClicked)
            },
            onImportDeviceContacts = {
                showImportSheet = false
                onUiEvent(ContactsUiEvent.ImportDeviceContacts)
            }
        )
    }
}

@Composable
private fun ContactsContent(
    uiState: ContactsUiState,
    isOverview: Boolean,
    listMode: ContactsListMode,
    innerPadding: PaddingValues,
    listState: LazyListState,
    onUiEvent: (ContactsUiEvent) -> Unit,
    onContactSelected: (ContactUi) -> Unit,
    currentMode: State<ContactsScreenMode>,
    selectedIds: State<Set<String>>
) {
    when (uiState) {
        is ContactsUiState.Loading -> {
            LoadingContactsContent(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
            )
        }

        is ContactsUiState.Empty -> {
            EmptyContactsContent(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(screenContentPadding(innerPadding))
            )
        }

        is ContactsUiState.Content -> {
            ContactsList(
                groups = remember(uiState.groups) { uiState.groups },
                listMode = listMode,
                innerPadding = innerPadding,
                listState = listState,
                onUiEvent = onUiEvent,
                onContactSelected = onContactSelected,
                currentMode = currentMode,
                selectedIds = selectedIds
            )
        }

        is ContactsUiState.Error -> {
            ContactsErrorContent(
                message = uiState.message,
                actionText =
                    if (isOverview) {
                        stringResource(Res.string.base_import_contact)
                    } else {
                        null
                    },
                onAction = {
                    if (isOverview) {
                        onUiEvent(ContactsUiEvent.ImportContactClicked)
                    }
                },
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(screenContentPadding(innerPadding))
            )
        }
    }
}

@Composable
private fun ContactsList(
    groups: List<ContactGroupUi>,
    listMode: ContactsListMode,
    innerPadding: PaddingValues,
    listState: LazyListState,
    onUiEvent: (ContactsUiEvent) -> Unit,
    onContactSelected: (ContactUi) -> Unit,
    currentMode: State<ContactsScreenMode>,
    selectedIds: State<Set<String>>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = screenListPadding(innerPadding),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)
    ) {
        if (listMode == ContactsListMode.OVERVIEW) {
            item(key = "notes") {
                NotesListItem(
                    onClick = { onUiEvent(ContactsUiEvent.NotesClicked) }
                )
            }
            item(key = "create_group") {
                CreateGroupListItem(
                    onClick = { onUiEvent(ContactsUiEvent.CreateGroupClicked) }
                )
            }
        }

        contactGroups(
            groups = groups,
            onContactClick = { contact ->
                when (currentMode.value) {
                    is ContactsScreenMode.Overview -> {
                        onUiEvent(
                            ContactsUiEvent.ContactClicked(
                                contactId = contact.id,
                                contactName = contact.displayName.orEmpty()
                            )
                        )
                    }

                    is ContactsScreenMode.AttachmentSelection -> selectSharableContact(
                        contact,
                        onContactSelected
                    )

                    is ContactsScreenMode.GroupSelection,
                    is ContactsScreenMode.MemberSelection -> {
                        onUiEvent(ContactsUiEvent.ContactSelectionToggled(contact.id))
                    }
                }
            },
            trailingContent = { contact ->
                when (listMode) {
                    ContactsListMode.OVERVIEW -> ContactStatus(contact = contact)
                    ContactsListMode.ATTACHMENT -> ContactSelectionCircle(
                        selected = false,
                        enabled = contact.preferredPhoneNumber != null
                    )

                    ContactsListMode.SELECTION -> ContactSelectionIndicator(
                        contactId = contact.id,
                        selectedIds = selectedIds
                    )
                }
            },
            swipeActions = { contact ->
                if (listMode == ContactsListMode.OVERVIEW) contact.overviewSwipeActions(onUiEvent) else emptyList()
            }
        )
    }
}

private enum class ContactsListMode { OVERVIEW, ATTACHMENT, SELECTION }

private fun ContactUi.overviewSwipeActions(onUiEvent: (ContactsUiEvent) -> Unit): List<SwipeRevealAction> =
    buildList {
        if (canAddToPhoneBook) {
            val phoneNumber =
                preferredPhoneNumber?.takeIf { it.isNotBlank() } ?: displayName.orEmpty()
            add(
                SwipeRevealAction(
                    tone = SwipeActionTone.PRIMARY,
                    onClick = { onUiEvent(ContactsUiEvent.AddToPhoneBookClicked(id, phoneNumber)) }
                ) {
                    Icon(
                        imageVector = SparrowIcons.ContactCard,
                        contentDescription = stringResource(Res.string.feature_contacts_swipe_add_phonebook)
                    )
                }
            )
        }
        add(
            SwipeRevealAction(
                tone = SwipeActionTone.DESTRUCTIVE,
                onClick = { onUiEvent(ContactsUiEvent.RemoveClicked(id, displayName)) }
            ) {
                Icon(
                    imageVector = SparrowIcons.Delete,
                    contentDescription = stringResource(Res.string.feature_contacts_swipe_remove)
                )
            }
        )
    }

private fun ContactsScreenMode.toListMode(): ContactsListMode = when (this) {
    is ContactsScreenMode.Overview -> ContactsListMode.OVERVIEW
    is ContactsScreenMode.AttachmentSelection -> ContactsListMode.ATTACHMENT
    is ContactsScreenMode.GroupSelection, is ContactsScreenMode.MemberSelection -> ContactsListMode.SELECTION
}

@Composable
private fun ContactSelectionIndicator(
    contactId: String,
    selectedIds: State<Set<String>>
) {
    val selected = remember(contactId, selectedIds) {
        derivedStateOf { contactId in selectedIds.value }
    }
    ContactSelectionCircle(selected = selected.value)
}

@Preview
@Composable
fun ContactsScreenPreview() {
    SparrowTheme {
        ContactsScreen(
            uiState =
                ContactsUiState.Content(
                    groups = listOf()
                ),
            mode = ContactsScreenMode.Overview(searchQuery = ""),
            onUiEvent = {}
        )
    }
}

private fun selectSharableContact(
    contact: ContactUi,
    onContactSelected: (ContactUi) -> Unit
) {
    if (contact.preferredPhoneNumber != null) onContactSelected(contact)
}
