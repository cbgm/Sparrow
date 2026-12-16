package com.cbgm.sparrow.feature.chats.presentation.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.error.userFacingError
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.navigation.requireRouteArgument
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.avatar.domain.model.AvatarEditResult
import com.cbgm.sparrow.feature.avatar.domain.usecase.ConsumeAvatarEditResultUseCase
import com.cbgm.sparrow.feature.chats.domain.usecase.draft.DeleteConversationDraftUseCase
import com.cbgm.sparrow.feature.chats.domain.usecase.group.ObserveGroupDetailsContextUseCase
import com.cbgm.sparrow.feature.chats.presentation.details.mapper.buildGroupVerificationSummary
import com.cbgm.sparrow.feature.chats.presentation.details.mapper.toGroupAvatarUiState
import com.cbgm.sparrow.feature.chats.presentation.details.mapper.toGroupVerificationUiState
import com.cbgm.sparrow.feature.chats.presentation.details.model.AddGroupMembersUiEvent
import com.cbgm.sparrow.feature.chats.presentation.details.model.GroupAvatarUiState
import com.cbgm.sparrow.feature.chats.presentation.details.model.GroupDescriptionUiState
import com.cbgm.sparrow.feature.chats.presentation.details.model.GroupDetailsUiEvent
import com.cbgm.sparrow.feature.chats.presentation.details.model.GroupLeavePrompt
import com.cbgm.sparrow.feature.chats.presentation.details.model.GroupLeaveUiState
import com.cbgm.sparrow.feature.chats.presentation.details.model.GroupTitleUiState
import com.cbgm.sparrow.feature.chats.presentation.details.model.GroupVerificationSummaryUiState
import com.cbgm.sparrow.feature.chats.presentation.details.model.GroupVerificationUiState
import com.cbgm.sparrow.feature.contacts.domain.model.Contact
import com.cbgm.sparrow.feature.contacts.domain.model.DeviceContactLinkStatus
import com.cbgm.sparrow.feature.contacts.domain.usecase.GetContactSafetyNumberUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.LinkAddedPhoneBookContactUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveContactsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.api.ConversationOrchestrator
import com.cbgm.sparrow.feature.conversationorchestration.api.awaitResult
import com.cbgm.sparrow.feature.conversationorchestration.api.command.GroupAdministrationCommand
import com.cbgm.sparrow.feature.identity.domain.usecase.ObservePendingRemoteIdentityChangesUseCase
import com.cbgm.sparrow.feature.membership.domain.model.GroupLeaveRequirement
import com.cbgm.sparrow.feature.membership.domain.usecase.GetGroupLeaveRequirementUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveWaitingForRouteUseCase
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_chats_error_details_resend_failed
import com.cbgm.sparrow.resources.feature_chats_error_group_avatar_remove_failed
import com.cbgm.sparrow.resources.feature_chats_error_group_avatar_save_failed
import com.cbgm.sparrow.resources.feature_chats_error_group_description_save_failed
import com.cbgm.sparrow.resources.feature_chats_error_group_leave_failed
import com.cbgm.sparrow.resources.feature_chats_error_group_leave_state_failed
import com.cbgm.sparrow.resources.feature_chats_error_group_name_save_failed
import com.cbgm.sparrow.resources.feature_chats_error_group_verification_sync_failed
import com.cbgm.sparrow.resources.feature_chats_error_invitation_resend_failed
import com.cbgm.sparrow.resources.feature_chats_error_member_promote_failed
import com.cbgm.sparrow.resources.feature_chats_error_member_remove_failed
import com.cbgm.sparrow.resources.feature_chats_error_member_verify_failed
import com.cbgm.sparrow.resources.feature_chats_error_members_add_failed
import com.cbgm.sparrow.resources.feature_chats_error_safety_number_failed
import com.cbgm.sparrow.resources.feature_chats_group_details_resent
import com.cbgm.sparrow.resources.feature_chats_group_invitation_resent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

class GroupVerificationViewModel(
    private val savedStateHandle: SavedStateHandle,
    observeGroupDetailsContext: ObserveGroupDetailsContextUseCase,
    private val orchestrator: ConversationOrchestrator,
    private val getContactSafetyNumber: GetContactSafetyNumberUseCase,
    observeContacts: ObserveContactsUseCase,
    private val consumeAvatarEditResult: ConsumeAvatarEditResultUseCase,
    private val getGroupLeaveRequirement: GetGroupLeaveRequirementUseCase,
    observePendingRemoteIdentityChanges: ObservePendingRemoteIdentityChangesUseCase,
    private val deleteConversationDraft: DeleteConversationDraftUseCase,
    observeWaitingForRoute: ObserveWaitingForRouteUseCase,
    private val linkAddedPhoneBookContact: LinkAddedPhoneBookContactUseCase
) : BaseViewModel() {
    /** Name, description and picture changes wait for a route like messages; the banner says so. */
    val waitingForRoute: StateFlow<Boolean> =
        observeWaitingForRoute().stateIn(viewModelScope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L), false)

    private val conversationId =
        savedStateHandle.requireRouteArgument<String>(AppRoute.GroupDetails::conversationId.name)
    private val restoredVerificationContactId =
        savedStateHandle.get<String>(VERIFICATION_CONTACT_ID_KEY)
    private val verificationState =
        MutableStateFlow(
            GroupVerificationSelectionState(
                selectedContactId = restoredVerificationContactId,
                isLoadingSafetyNumber = restoredVerificationContactId != null
            )
        )
    private val memberManagementState =
        MutableStateFlow(
            GroupMemberManagementState(
                selectedContactIds =
                    savedStateHandle
                        .get<Array<String>>(SELECTED_CONTACT_IDS_KEY)
                        .orEmpty()
                        .toSet(),
                searchQuery = savedStateHandle.get<String>(MEMBER_SEARCH_QUERY_KEY).orEmpty()
            )
        )
    private val leaveState = MutableStateFlow(GroupLeaveUiState())
    private val avatarActionState = MutableStateFlow(GroupAvatarActionState())
    private val titleActionState = MutableStateFlow(GroupTitleActionState())
    private val descriptionActionState = MutableStateFlow(GroupDescriptionActionState())
    private val contacts = observeContacts()

    private val groupOverviewFlow =
        combine(
            observeGroupDetailsContext(conversationId),
            avatarActionState,
            titleActionState,
            descriptionActionState,
            combine(observePendingRemoteIdentityChanges(), contacts) { changes, contacts ->
                changes to contacts.toPhoneBookCandidates()
            }
        ) { context, avatarAction, titleAction, descriptionAction, (identityChanges, phoneBookCandidates) ->
            val groupState = context.verification
            val administration = context.administration
            val summary =
                buildGroupVerificationSummary(
                    isLocalAdmin = administration.isLocalAdmin || groupState.context.isLocalAdmin,
                    isLocalMemberActive = groupState.context.isLocalMemberActive,
                    isLocalCreator = groupState.context.isLocalCreator,
                    ownerContactId = groupState.context.ownerContactId,
                    ownerDisplayName = groupState.ownerDisplayName,
                    ownInvitationId = groupState.context.ownInvitationId,
                    isLeavePending = groupState.context.isLeavePending,
                    rows = groupState.pairs,
                    remoteAdminContactIds = administration.adminContactIds,
                    currentMemberContactIds = administration.currentMemberContactIds,
                    promotableContactIds = administration.promotableContactIds,
                    requiresAdminPromotionBeforeLeave = administration.requiresPromotionBeforeLeave,
                    phoneBookCandidates = phoneBookCandidates
                ).withIdentityReviews(identityChanges.mapTo(mutableSetOf()) { change -> change.peerId })

            GroupOverviewSnapshot(
                summary = summary,
                avatar =
                    toGroupAvatarUiState(
                        groupId = conversationId,
                        title = context.conversation?.title.orEmpty(),
                        hasAvatar = context.avatarMetadata.hasAvatar,
                        canEdit = summary.isLocalAdmin,
                        isSaving = avatarAction.isSaving,
                        errorMessage = avatarAction.errorMessage
                    ),
                title =
                    GroupTitleUiState(
                        title = context.conversation?.title.orEmpty(),
                        canEdit = summary.isLocalAdmin,
                        isSaving = titleAction.isSaving,
                        errorMessage = titleAction.errorMessage
                    ),
                description =
                    GroupDescriptionUiState(
                        description = context.description.description.orEmpty(),
                        canEdit = summary.isLocalAdmin,
                        isSaving = descriptionAction.isSaving,
                        errorMessage = descriptionAction.errorMessage
                    )
            )
        }

    val uiState: StateFlow<GroupVerificationUiState> =
        combine(
            groupOverviewFlow,
            verificationState,
            contacts,
            memberManagementState,
            leaveState
        ) { overview, verification, contacts, memberManagement, leave ->
            toGroupVerificationUiState(
                summary = overview.summary,
                groupAvatar = overview.avatar,
                groupTitle = overview.title,
                groupDescription = overview.description,
                contacts = contacts,
                selectedContactId = verification.selectedContactId,
                safetyNumber = verification.safetyNumber,
                isLoadingSafetyNumber = verification.isLoadingSafetyNumber,
                isVerifying = verification.isVerifying,
                verificationError = verification.errorMessage,
                selectedContactIds = memberManagement.selectedContactIds,
                searchQuery = memberManagement.searchQuery,
                removalCandidateContactId = memberManagement.removalCandidateContactId,
                promotionCandidateContactId = memberManagement.promotionCandidateContactId,
                isUpdatingMembers = memberManagement.isUpdating,
                memberManagementError = memberManagement.errorMessage,
                completedRevision = memberManagement.completedRevision,
                leave = leave
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            initialValue = GroupVerificationUiState()
        )

    init {
        persistMemberSelection()
        restoredVerificationContactId?.let(::loadSafetyNumber)
        synchronize()
    }

    fun onUiEvent(event: GroupDetailsUiEvent) {
        when (event) {
            GroupDetailsUiEvent.BackClicked -> navigator.popBackStack()
            is GroupDetailsUiEvent.VerifyMemberClicked -> selectMember(event.contactId)
            is GroupDetailsUiEvent.RemoveMemberClicked -> requestMemberRemoval(event.contactId)
            is GroupDetailsUiEvent.PromoteMemberClicked -> requestMemberPromotion(event.contactId)
            is GroupDetailsUiEvent.ResendInvitationClicked -> resendInvitation(event.contactId)
            is GroupDetailsUiEvent.ResendDetailsClicked -> resendDetails(event.contactId)
            GroupDetailsUiEvent.IdentityReviewClicked -> navigator.navigateTo(AppRoute.Invitations())
            is GroupDetailsUiEvent.PromoteMemberAndLeaveClicked -> promoteMemberAndLeave(event.contactId)
            GroupDetailsUiEvent.VerifySelectedMemberClicked -> verifySelectedMember()
            GroupDetailsUiEvent.VerificationBackClicked -> dismissVerification()
            GroupDetailsUiEvent.MemberRemovalConfirmed -> confirmMemberRemoval()
            GroupDetailsUiEvent.MemberRemovalDismissed -> dismissMemberRemoval()
            GroupDetailsUiEvent.MemberPromotionConfirmed -> confirmMemberPromotion()
            GroupDetailsUiEvent.MemberPromotionDismissed -> dismissMemberPromotion()
            GroupDetailsUiEvent.LeaveGroupConfirmed -> leaveGroup()
            GroupDetailsUiEvent.LeaveGroupDismissed -> dismissLeavePrompt()
            GroupDetailsUiEvent.LeaveGroupClicked -> requestLeave()
            is GroupDetailsUiEvent.AvatarSelected -> saveGroupAvatar(event.result)
            GroupDetailsUiEvent.RemoveGroupAvatarClicked -> removeCurrentGroupAvatar()
            is GroupDetailsUiEvent.SaveGroupTitleClicked -> saveGroupTitle(event.title)
            is GroupDetailsUiEvent.SaveGroupDescriptionClicked -> saveGroupDescription(event.description)
            is GroupDetailsUiEvent.AddedToPhoneBook -> linkPhoneBookEntry(event.contactId, event.phoneNumber)
            GroupDetailsUiEvent.AddMembersClicked,
            is GroupDetailsUiEvent.AddToPhoneBookClicked -> Unit
            GroupDetailsUiEvent.MediaAndFilesClicked ->
                navigator.navigateTo(AppRoute.AttachmentManagement(conversationId))
        }
    }

    // The member list observes the contacts, so the linked name replaces the number on its own.
    private fun linkPhoneBookEntry(contactId: String, phoneNumber: String) {
        viewModelScope.launch {
            linkAddedPhoneBookContact(contactId, phoneNumber)
                .onFailure { error ->
                    SparrowLog.error("GroupVerificationViewModel", "Linking the new phone book entry failed", error)
                }
        }
    }

    private fun List<Contact>.toPhoneBookCandidates(): Map<String, String> =
        filter { contact -> contact.deviceContactLinkStatus != DeviceContactLinkStatus.LINKED }
            .associate { contact ->
                contact.id to (contact.preferredPhoneNumber?.value?.takeIf(String::isNotBlank) ?: contact.displayName.orEmpty())
            }

    fun onUiEvent(event: AddGroupMembersUiEvent) {
        when (event) {
            is AddGroupMembersUiEvent.SearchQueryChanged -> updateMemberSearchQuery(event.query)
            is AddGroupMembersUiEvent.ContactSelected -> toggleMemberSelection(event.contactId)
            AddGroupMembersUiEvent.AddMembersClicked -> addSelectedMembers()
            AddGroupMembersUiEvent.BackClicked -> Unit
        }
    }

    private fun saveGroupAvatar(result: AvatarEditResult) {
        if (avatarActionState.value.isSaving) return

        avatarActionState.value = GroupAvatarActionState(isSaving = true)
        viewModelScope.launch {
            consumeAvatarEditResult(result)
                .fold(
                    onSuccess =
                        { bytes -> orchestrator.awaitResult(GroupAdministrationCommand.ChangeAvatar(conversationId, bytes)) },
                    onFailure = { error -> Result.failure(error) }
                ).onSuccess {
                    avatarActionState.value = GroupAvatarActionState()
                }.onFailure { error ->
                    avatarActionState.value =
                        GroupAvatarActionState(
                            errorMessage = userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_group_avatar_save_failed)
                        )
                }
        }
    }

    private fun removeCurrentGroupAvatar() {
        if (avatarActionState.value.isSaving) return

        avatarActionState.value = GroupAvatarActionState(isSaving = true)
        viewModelScope.launch {
            orchestrator.awaitResult(GroupAdministrationCommand.RemoveAvatar(conversationId))
                .onSuccess { avatarActionState.value = GroupAvatarActionState() }
                .onFailure { error ->
                    avatarActionState.value =
                        GroupAvatarActionState(
                            errorMessage = userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_group_avatar_remove_failed)
                        )
                }
        }
    }

    private fun saveGroupTitle(title: String) {
        if (!uiState.value.summary.isLocalAdmin || titleActionState.value.isSaving) return

        val normalizedTitle = title.trim()
        if (normalizedTitle.isBlank()) return

        titleActionState.value = GroupTitleActionState(isSaving = true)
        viewModelScope.launch {
            orchestrator.awaitResult(GroupAdministrationCommand.ChangeTitle(conversationId, normalizedTitle))
                .onSuccess { titleActionState.value = GroupTitleActionState() }
                .onFailure { error ->
                    titleActionState.value =
                        GroupTitleActionState(
                            errorMessage = userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_group_name_save_failed)
                        )
                }
        }
    }

    private fun saveGroupDescription(description: String) {
        if (!uiState.value.summary.isLocalAdmin || descriptionActionState.value.isSaving) return

        descriptionActionState.value = GroupDescriptionActionState(isSaving = true)
        viewModelScope.launch {
            orchestrator.awaitResult(GroupAdministrationCommand.ChangeDescription(conversationId, description))
                .onSuccess { descriptionActionState.value = GroupDescriptionActionState() }
                .onFailure { error ->
                    descriptionActionState.value =
                        GroupDescriptionActionState(
                            errorMessage = userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_group_description_save_failed)
                        )
                }
        }
    }

    private fun persistMemberSelection() {
        viewModelScope.launch {
            memberManagementState.collect { state ->
                savedStateHandle[MEMBER_SEARCH_QUERY_KEY] = state.searchQuery
                savedStateHandle[SELECTED_CONTACT_IDS_KEY] = state.selectedContactIds.toTypedArray()
            }
        }
    }

    private fun synchronize() {
        viewModelScope.launch {
            orchestrator.awaitResult(GroupAdministrationCommand.SynchronizeVerification(conversationId))
                .onFailure { error ->
                    verificationState.update { state ->
                        state.copy(
                            errorMessage =
                                userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_group_verification_sync_failed)
                        )
                    }
                }
        }
    }

    private fun selectMember(contactId: String) {
        val canVerify =
            uiState.value.summary.members.any { candidate ->
                candidate.contactId == contactId &&
                    candidate.canVerify
            }
        if (!canVerify || verificationState.value.isLoadingSafetyNumber) {
            return
        }

        selectVerificationContact(contactId)
        loadSafetyNumber(contactId)
    }

    private fun selectVerificationContact(contactId: String) {
        savedStateHandle[VERIFICATION_CONTACT_ID_KEY] = contactId
        verificationState.value =
            GroupVerificationSelectionState(
                selectedContactId = contactId,
                isLoadingSafetyNumber = true
            )
    }

    private fun loadSafetyNumber(contactId: String) {
        viewModelScope.launch {
            getContactSafetyNumber
                .invoke(contactId = contactId)
                .onSuccess { safetyNumber ->
                    verificationState.update { current ->
                        if (current.selectedContactId != contactId) {
                            current
                        } else {
                            current.copy(
                                safetyNumber = safetyNumber.singleLine,
                                isLoadingSafetyNumber = false
                            )
                        }
                    }
                }.onFailure { error ->
                    SparrowLog.error("GroupVerificationViewModel", "Group operation failed", error)
                    verificationState.update { current ->
                        if (current.selectedContactId != contactId) {
                            current
                        } else {
                            current.copy(
                                safetyNumber = "",
                                isLoadingSafetyNumber = false,
                                errorMessage =
                                    userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_safety_number_failed)
                            )
                        }
                    }
                }
        }
    }

    private fun verifySelectedMember() {
        val current = verificationState.value
        val contactId = current.selectedContactId ?: return

        if (
            current.safetyNumber.isBlank() ||
            current.isLoadingSafetyNumber ||
            current.isVerifying
        ) {
            return
        }

        verificationState.update { state ->
            state.copy(
                isVerifying = true,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            orchestrator.awaitResult(
                GroupAdministrationCommand.VerifyMember(groupId = conversationId, contactId = contactId)
            ).onSuccess {
                clearVerificationSelection()
            }.onFailure { error ->
                verificationState.update { state ->
                    state.copy(
                        isVerifying = false,
                        errorMessage =
                            userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_member_verify_failed)
                    )
                }
            }
        }
    }

    private fun dismissVerification() {
        if (!verificationState.value.isVerifying) {
            clearVerificationSelection()
        }
    }

    private fun clearVerificationSelection() {
        savedStateHandle.remove<String>(VERIFICATION_CONTACT_ID_KEY)
        verificationState.value = GroupVerificationSelectionState()
    }

    private fun updateMemberSearchQuery(query: String) {
        memberManagementState.update { state ->
            state.copy(searchQuery = query, errorMessage = null)
        }
    }

    private fun toggleMemberSelection(contactId: String) {
        if (memberManagementState.value.isUpdating) {
            return
        }
        memberManagementState.update { state ->
            val selected =
                state.selectedContactIds.toMutableSet().apply {
                    if (!add(contactId)) {
                        remove(contactId)
                    }
                }
            state.copy(
                selectedContactIds = selected,
                errorMessage = null
            )
        }
    }

    private fun addSelectedMembers() {
        val selectedContactIds = memberManagementState.value.selectedContactIds
        if (selectedContactIds.isEmpty() || memberManagementState.value.isUpdating) {
            return
        }

        memberManagementState.update { state ->
            state.copy(isUpdating = true, errorMessage = null)
        }
        viewModelScope.launch {
            orchestrator.awaitResult(GroupAdministrationCommand.AddMembers(conversationId, selectedContactIds))
                .onSuccess {
                    memberManagementState.update { state ->
                        state.copy(
                            selectedContactIds = emptySet(),
                            searchQuery = "",
                            isUpdating = false,
                            completedRevision = state.completedRevision + 1
                        )
                    }
                }.onFailure { error ->
                    memberManagementState.update { state ->
                        state.copy(
                            isUpdating = false,
                            errorMessage = userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_members_add_failed)
                        )
                    }
                }
        }
    }

    /**
     * Adding a contact whose invitation is still pending sends that invitation again (a new one once it expired), so
     * a stuck invitation is retried without removing and adding the contact.
     */
    private fun resendInvitation(contactId: String) {
        if (!uiState.value.summary.isLocalAdmin || memberManagementState.value.isUpdating) return
        memberManagementState.update { state -> state.copy(isUpdating = true, errorMessage = null) }
        viewModelScope.launch {
            orchestrator.awaitResult(GroupAdministrationCommand.AddMembers(conversationId, setOf(contactId)))
                .onSuccess {
                    memberManagementState.update { state -> state.copy(isUpdating = false) }
                    SparrowLog.hint(getString(Res.string.feature_chats_group_invitation_resent))
                }.onFailure { error ->
                    val text = userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_invitation_resend_failed)
                    memberManagementState.update { state -> state.copy(isUpdating = false, errorMessage = text) }
                }
        }
    }

    /** The group's current name, description, picture and pinned message go to this member again. */
    private fun resendDetails(contactId: String) {
        if (!uiState.value.summary.isLocalAdmin) return
        viewModelScope.launch {
            orchestrator.awaitResult(GroupAdministrationCommand.ResendGroupDetails(conversationId, contactId))
                .onSuccess { SparrowLog.hint(getString(Res.string.feature_chats_group_details_resent)) }
                .onFailure { error ->
                    SparrowLog.showError(
                        userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_details_resend_failed)
                    )
                }
        }
    }

    private fun requestMemberRemoval(contactId: String) {
        if (!uiState.value.summary.isLocalAdmin || memberManagementState.value.isUpdating) {
            return
        }
        memberManagementState.update { state ->
            state.copy(
                removalCandidateContactId = contactId,
                errorMessage = null
            )
        }
    }

    private fun dismissMemberRemoval() {
        if (!memberManagementState.value.isUpdating) {
            memberManagementState.update { state ->
                state.copy(
                    removalCandidateContactId = null,
                    errorMessage = null
                )
            }
        }
    }

    private fun confirmMemberRemoval() {
        val contactId = memberManagementState.value.removalCandidateContactId ?: return
        if (memberManagementState.value.isUpdating) {
            return
        }

        memberManagementState.update { state ->
            state.copy(isUpdating = true, errorMessage = null)
        }
        viewModelScope.launch {
            orchestrator.awaitResult(GroupAdministrationCommand.RemoveMember(conversationId, contactId))
                .onSuccess {
                    memberManagementState.update { state ->
                        state.copy(
                            removalCandidateContactId = null,
                            isUpdating = false,
                            completedRevision = state.completedRevision + 1
                        )
                    }
                }.onFailure { error ->
                    memberManagementState.update { state ->
                        state.copy(
                            isUpdating = false,
                            errorMessage = userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_member_remove_failed)
                        )
                    }
                }
        }
    }

    private fun requestMemberPromotion(contactId: String) {
        val summary = uiState.value.summary
        if (
            !summary.isLocalAdmin || contactId !in summary.promotableContactIds || memberManagementState.value.isUpdating
        ) {
            return
        }
        memberManagementState.update { state ->
            state.copy(promotionCandidateContactId = contactId, errorMessage = null)
        }
    }

    private fun dismissMemberPromotion() {
        if (!memberManagementState.value.isUpdating) {
            memberManagementState.update { state ->
                state.copy(promotionCandidateContactId = null, errorMessage = null)
            }
        }
    }

    private fun confirmMemberPromotion() {
        val contactId = memberManagementState.value.promotionCandidateContactId ?: return
        if (memberManagementState.value.isUpdating) return
        memberManagementState.update { state -> state.copy(isUpdating = true, errorMessage = null) }
        viewModelScope.launch {
            orchestrator.awaitResult(GroupAdministrationCommand.PromoteMember(conversationId, contactId))
                .onSuccess {
                    memberManagementState.update { state ->
                        state.copy(
                            promotionCandidateContactId = null,
                            isUpdating = false,
                            completedRevision = state.completedRevision + 1
                        )
                    }
                }.onFailure { error ->
                    memberManagementState.update { state ->
                        state.copy(
                            isUpdating = false,
                            errorMessage = userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_member_promote_failed)
                        )
                    }
                }
        }
    }

    private fun promoteMemberAndLeave(contactId: String) {
        if (memberManagementState.value.isUpdating || leaveState.value.isLeaving) return
        memberManagementState.update { state -> state.copy(isUpdating = true, errorMessage = null) }
        leaveState.update { state -> state.copy(isLeaving = true, errorMessage = null) }
        viewModelScope.launch {
            orchestrator.awaitResult(GroupAdministrationCommand.TransferAdminAndLeave(conversationId, contactId))
                .onSuccess {
                    memberManagementState.update { state -> state.copy(isUpdating = false) }
                    leaveState.value = GroupLeaveUiState(isLeaveRequested = true)
                    navigator.popBackStackTo(AppRoute.Main)
                }.onFailure { error ->
                    SparrowLog.error("GroupVerificationViewModel", "Group operation failed", error)
                    leaveState.update { state ->
                        state.copy(
                            prompt = GroupLeavePrompt.PROMOTE_ADMIN,
                            isLeaving = false
                        )
                    }
                    memberManagementState.update { state ->
                        state.copy(
                            isUpdating = false,
                            errorMessage = userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_member_promote_failed)
                        )
                    }
                }
        }
    }

    private fun requestLeave() {
        if (leaveState.value.isLeaving || leaveState.value.isLeaveRequested) return

        viewModelScope.launch {
            getGroupLeaveRequirement(conversationId)
                .onSuccess { requirement ->
                    val prompt =
                        when (requirement) {
                            GroupLeaveRequirement.CanLeave -> GroupLeavePrompt.CONFIRM
                            is GroupLeaveRequirement.PromoteAdminFirst -> GroupLeavePrompt.PROMOTE_ADMIN
                        }
                    leaveState.value = GroupLeaveUiState(prompt = prompt)
                }.onFailure { error ->
                    leaveState.value =
                        GroupLeaveUiState(
                            errorMessage = userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_group_leave_state_failed)
                        )
                }
        }
    }

    private fun leaveGroup() {
        if (
            leaveState.value.isLeaving ||
            leaveState.value.isLeaveRequested
        ) {
            return
        }

        leaveState.update { state ->
            state.copy(
                prompt = GroupLeavePrompt.CONFIRM,
                isLeaving = true,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            orchestrator.awaitResult(GroupAdministrationCommand.LeaveGroup(conversationId))
                .onSuccess {
                    // Before the chat screen behind closes, so it cannot save the draft again.
                    deleteConversationDraft(conversationId).onFailure { failure ->
                        SparrowLog.error("GroupVerificationViewModel", "Could not delete the draft of a left group", failure)
                    }
                    leaveState.value = GroupLeaveUiState(isLeaveRequested = true)
                    navigator.popBackStackTo(AppRoute.Main)
                }.onFailure { error ->
                    leaveState.value =
                        GroupLeaveUiState(
                            prompt = GroupLeavePrompt.CONFIRM,
                            errorMessage = userFacingError("GroupVerificationViewModel", error, Res.string.feature_chats_error_group_leave_failed)
                        )
                }
        }
    }

    private fun dismissLeavePrompt() {
        if (!leaveState.value.isLeaving) {
            leaveState.value = GroupLeaveUiState()
        }
    }

    private data class GroupOverviewSnapshot(
        val summary: GroupVerificationSummaryUiState,
        val avatar: GroupAvatarUiState,
        val title: GroupTitleUiState,
        val description: GroupDescriptionUiState
    )

    private data class GroupAvatarActionState(
        val isSaving: Boolean = false,
        val errorMessage: String? = null
    )

    private data class GroupTitleActionState(
        val isSaving: Boolean = false,
        val errorMessage: String? = null
    )

    private data class GroupDescriptionActionState(
        val isSaving: Boolean = false,
        val errorMessage: String? = null
    )

    private data class GroupVerificationSelectionState(
        val selectedContactId: String? = null,
        val safetyNumber: String = "",
        val isLoadingSafetyNumber: Boolean = false,
        val isVerifying: Boolean = false,
        val errorMessage: String? = null
    )

    private data class GroupMemberManagementState(
        val selectedContactIds: Set<String> = emptySet(),
        val searchQuery: String = "",
        val removalCandidateContactId: String? = null,
        val promotionCandidateContactId: String? = null,
        val isUpdating: Boolean = false,
        val errorMessage: String? = null,
        val completedRevision: Int = 0
    )

    private companion object {
        const val VERIFICATION_CONTACT_ID_KEY = "verificationContactId"
        const val MEMBER_SEARCH_QUERY_KEY = "memberSearchQuery"
        const val SELECTED_CONTACT_IDS_KEY = "selectedContactIds"
    }
}

private fun GroupVerificationSummaryUiState.withIdentityReviews(peerIds: Set<String>): GroupVerificationSummaryUiState =
    if (peerIds.isEmpty()) {
        this
    } else {
        copy(members = members.map { member -> member.copy(identityReviewPending = member.contactId in peerIds) })
    }
