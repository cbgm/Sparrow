package com.cbgm.sparrow.feature.chats.presentation.details

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.core.ui.component.SparrowAlertDialog
import com.cbgm.sparrow.core.ui.component.SparrowDialogAction
import com.cbgm.sparrow.core.ui.component.SparrowDialogListItem
import com.cbgm.sparrow.core.ui.theme.Alpha
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.feature.chats.presentation.details.model.AddGroupMembersUiEvent
import com.cbgm.sparrow.feature.chats.presentation.details.model.GroupDetailsUiEvent
import com.cbgm.sparrow.feature.chats.presentation.details.model.GroupDetailsUiState
import com.cbgm.sparrow.feature.chats.presentation.details.model.GroupLeavePrompt
import com.cbgm.sparrow.feature.chats.presentation.details.model.GroupMemberVerificationUiState
import com.cbgm.sparrow.feature.chats.presentation.verification.GroupMemberVerificationFlow
import com.cbgm.sparrow.feature.contacts.device.rememberDeviceContactInsertLauncher
import com.cbgm.sparrow.feature.identity.presentation.verification.IdentityVerificationScreen
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_cancel
import com.cbgm.sparrow.resources.feature_chats_group_leave
import com.cbgm.sparrow.resources.feature_chats_group_leave_description
import com.cbgm.sparrow.resources.feature_chats_group_promote_admin
import com.cbgm.sparrow.resources.feature_chats_group_promote_admin_button
import com.cbgm.sparrow.resources.feature_chats_group_promote_admin_description
import com.cbgm.sparrow.resources.feature_chats_group_promote_before_leave
import com.cbgm.sparrow.resources.feature_chats_group_promote_before_leave_description
import com.cbgm.sparrow.resources.feature_chats_group_remove_member
import com.cbgm.sparrow.resources.feature_chats_group_remove_member_description
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private enum class DetailsContent {
    Overview,
    VerifyIdentity,
    AddMembers
}

@Composable
fun GroupDetailsFlow(
    conversationId: String,
    modifier: Modifier = Modifier,
    requestLeave: Boolean = false
) {
    val verificationViewModel = koinViewModel<GroupVerificationViewModel>()
    val uiState by verificationViewModel.uiState.collectAsStateWithLifecycle()
    val waitingForRoute by verificationViewModel.waitingForRoute.collectAsStateWithLifecycle()
    var content by rememberSaveable {
        mutableStateOf(DetailsContent.Overview)
    }
    var observedMembershipRevision by rememberSaveable {
        mutableIntStateOf(uiState.memberManagement.completedRevision)
    }

    var initialLeaveRequestHandled by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(requestLeave, uiState.summary.hasAuthoritativeState) {
        if (requestLeave && uiState.summary.hasAuthoritativeState && !initialLeaveRequestHandled) {
            initialLeaveRequestHandled = true
            verificationViewModel.onUiEvent(GroupDetailsUiEvent.LeaveGroupClicked)
        }
    }

    LaunchedEffect(uiState.memberManagement.completedRevision) {
        val revision = uiState.memberManagement.completedRevision
        if (revision > observedMembershipRevision) {
            observedMembershipRevision = revision
            content = DetailsContent.Overview
        }
    }

    var addingContactId by rememberSaveable { mutableStateOf<String?>(null) }
    val addToPhoneBook =
        rememberDeviceContactInsertLauncher(
            onContactInserted = { phoneNumber ->
                addingContactId?.let { contactId ->
                    verificationViewModel.onUiEvent(GroupDetailsUiEvent.AddedToPhoneBook(contactId, phoneNumber))
                }
                addingContactId = null
            }
        )

    val visibleContent =
        when {
            content == DetailsContent.VerifyIdentity && uiState.selectedMember == null ->
                DetailsContent.Overview

            else -> content
        }

    AnimatedContent(
        targetState = visibleContent,
        modifier = modifier,
        transitionSpec = {
            if (targetState != DetailsContent.Overview) {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Left,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) togetherWith
                    slideOutOfContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Left,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    )
            } else {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Right,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) togetherWith
                    slideOutOfContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Right,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    )
            }
        }
    ) { target ->
        when (target) {
            DetailsContent.Overview -> {
                GroupDetailsScreen(
                    uiState = GroupDetailsUiState.Content(
                        summary = uiState.summary,
                        groupAvatar = uiState.groupAvatar,
                        groupTitle = uiState.groupTitle,
                        groupDescription = uiState.groupDescription
                    ),
                    waitingForRoute = waitingForRoute,
                    onUiEvent = { event ->
                        handleOverviewUiEvent(
                            event = event,
                            viewModel = verificationViewModel,
                            onContentChanged = { content = it },
                            onLeaveRequested = {
                                verificationViewModel.onUiEvent(GroupDetailsUiEvent.LeaveGroupClicked)
                            },
                            onAddToPhoneBook = { request ->
                                addingContactId = request.contactId
                                addToPhoneBook(request.phoneNumber)
                            }
                        )
                    }
                )
            }

            DetailsContent.VerifyIdentity -> {
                uiState.selectedMember?.let { member ->
                    IdentityVerificationScreen(
                        contactName = member.displayName,
                        safetyNumber = uiState.safetyNumber,
                        isLoadingSafetyNumber = uiState.isLoadingSafetyNumber,
                        isVerifying = uiState.isVerifying,
                        errorMessage = uiState.errorMessage,
                        onConfirm = {
                            verificationViewModel.onUiEvent(GroupDetailsUiEvent.VerifySelectedMemberClicked)
                        },
                        scanner = { enabled ->
                            member.contactId?.let { contactId ->
                                GroupMemberVerificationFlow(
                                    groupId = conversationId,
                                    contactId = contactId,
                                    enabled = enabled,
                                    onVerified = {
                                        verificationViewModel.onUiEvent(GroupDetailsUiEvent.VerificationBackClicked)
                                        content = DetailsContent.Overview
                                    }
                                )
                            }
                        },
                        onBack = {
                            verificationViewModel.onUiEvent(GroupDetailsUiEvent.VerificationBackClicked)
                            content = DetailsContent.Overview
                        }
                    )
                }
            }

            DetailsContent.AddMembers -> {
                AddGroupMembersScreen(
                    uiState = uiState.memberManagement,
                    onUiEvent = { event ->
                        if (event == AddGroupMembersUiEvent.BackClicked) {
                            content = DetailsContent.Overview
                        } else {
                            verificationViewModel.onUiEvent(event)
                        }
                    }
                )
            }
        }
    }

    RemoveDialog(
        member = uiState.memberManagement.removalCandidate,
        isRemoving = uiState.memberManagement.isUpdating,
        errorMessage = uiState.memberManagement.errorMessage,
        onApprove = { verificationViewModel.onUiEvent(GroupDetailsUiEvent.MemberRemovalConfirmed) },
        onDismiss = { verificationViewModel.onUiEvent(GroupDetailsUiEvent.MemberRemovalDismissed) }
    )

    uiState.memberManagement.promotionCandidate?.let { member ->
        PromoteDialog(
            member = member,
            isUpdating = uiState.memberManagement.isUpdating,
            errorMessage = uiState.memberManagement.errorMessage,
            onApprove = { verificationViewModel.onUiEvent(GroupDetailsUiEvent.MemberPromotionConfirmed) },
            onDismiss = { verificationViewModel.onUiEvent(GroupDetailsUiEvent.MemberPromotionDismissed) }
        )
    }

    val promotableMembers =
        uiState.summary.members.filter { member ->
            member.contactId in uiState.summary.promotableContactIds
        }

    PromoteBeforeLeaveDialog(
        isVisible = uiState.leave.prompt == GroupLeavePrompt.PROMOTE_ADMIN,
        members = promotableMembers,
        isUpdating = uiState.memberManagement.isUpdating,
        errorMessage = uiState.memberManagement.errorMessage,
        onSelect = { contactId ->
            verificationViewModel.onUiEvent(
                GroupDetailsUiEvent.PromoteMemberAndLeaveClicked(contactId)
            )
        },
        onDismiss = { verificationViewModel.onUiEvent(GroupDetailsUiEvent.LeaveGroupDismissed) }
    )

    LeaveDialog(
        isVisible = uiState.leave.prompt == GroupLeavePrompt.CONFIRM,
        isRemoving = uiState.leave.isLeaving,
        errorMessage = uiState.leave.errorMessage,
        onApprove = { verificationViewModel.onUiEvent(GroupDetailsUiEvent.LeaveGroupConfirmed) },
        onDismiss = {
            verificationViewModel.onUiEvent(GroupDetailsUiEvent.LeaveGroupDismissed)
        }
    )
}

private fun handleOverviewUiEvent(
    event: GroupDetailsUiEvent,
    viewModel: GroupVerificationViewModel,
    onContentChanged: (DetailsContent) -> Unit,
    onLeaveRequested: () -> Unit,
    onAddToPhoneBook: (GroupDetailsUiEvent.AddToPhoneBookClicked) -> Unit
) {
    when (event) {
        GroupDetailsUiEvent.AddMembersClicked -> onContentChanged(DetailsContent.AddMembers)
        GroupDetailsUiEvent.LeaveGroupClicked -> onLeaveRequested()
        is GroupDetailsUiEvent.AddToPhoneBookClicked -> onAddToPhoneBook(event)
        is GroupDetailsUiEvent.VerifyMemberClicked -> {
            viewModel.onUiEvent(event)
            onContentChanged(DetailsContent.VerifyIdentity)
        }

        else -> viewModel.onUiEvent(event)
    }
}

@Composable
private fun DestructiveGroupActionDescription(description: String) {
    Text(text = description)
}

@Composable
private fun LeaveDialog(
    isVisible: Boolean,
    isRemoving: Boolean,
    errorMessage: String?,
    onApprove: () -> Unit,
    onDismiss: () -> Unit
) {
    SparrowAlertDialog(
        isVisible = isVisible,
        onDismissRequest = {},
        title = stringResource(Res.string.feature_chats_group_leave),
        text = {
            DestructiveGroupActionDescription(
                description = stringResource(Res.string.feature_chats_group_leave_description)
            )

            errorMessage?.let { message ->
                Text(
                    text = message,
                    modifier = Modifier.padding(top = MaterialTheme.spacing.medium),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = {
            SparrowDialogAction(
                onClick = onApprove,
                color = MaterialTheme.colorScheme.error,
                content = {
                    if (isRemoving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Dimens.GroupDetailsScreen.verificationProgressSize),
                            color = MaterialTheme.colorScheme.error,
                            strokeWidth = Dimens.Base.progressIndicatorStrokeWidth
                        )
                    } else {
                        Text(text = stringResource(Res.string.feature_chats_group_leave))
                    }
                }
            )
        },
        dismissButton = {
            SparrowDialogAction(
                onClick = onDismiss,
                text = stringResource(Res.string.base_cancel),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

@Preview
@Composable
private fun LeaveDialogPreview() {
    SparrowTheme {
        LeaveDialog(
            isVisible = true,
            isRemoving = true,
            errorMessage = null,
            onApprove = {},
            onDismiss = {}
        )
    }
}

@Composable
private fun PromoteBeforeLeaveDialog(
    isVisible: Boolean,
    members: List<GroupMemberVerificationUiState>,
    isUpdating: Boolean,
    errorMessage: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    SparrowAlertDialog(
        isVisible = isVisible,
        onDismissRequest = {},
        title = stringResource(Res.string.feature_chats_group_promote_before_leave),
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.feature_chats_group_promote_before_leave_description))
                members.forEachIndexed { index, member ->
                    val contactId = member.contactId ?: return@forEachIndexed
                    SparrowDialogListItem(
                        text = member.displayName,
                        isEnabled = !isUpdating,
                        onClick = { onSelect(contactId) }
                    )
                    if (index < members.lastIndex) {
                        HorizontalDivider(
                            thickness = Dimens.Base.dividerThickness,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = Alpha.divider)
                        )
                    }
                }
                errorMessage?.let { message ->
                    Text(
                        text = message,
                        modifier = Modifier.padding(top = MaterialTheme.spacing.groupDetailsScreen.dialogErrorTopPadding),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            SparrowDialogAction(
                onClick = onDismiss,
                text = stringResource(Res.string.base_cancel),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

@Preview
@Composable
private fun PromoteBeforeLeaveDialogPreview() {
    SparrowTheme {
        PromoteBeforeLeaveDialog(
            isVisible = true,
            members = GroupDetailsPreviewData.summary.members,
            isUpdating = false,
            errorMessage = null,
            onSelect = {},
            onDismiss = {}
        )
    }
}

@Composable
private fun PromoteDialog(
    member: GroupMemberVerificationUiState,
    isUpdating: Boolean,
    errorMessage: String?,
    onApprove: () -> Unit,
    onDismiss: () -> Unit
) {
    SparrowAlertDialog(
        isVisible = true,
        onDismissRequest = {},
        title = stringResource(Res.string.feature_chats_group_promote_admin),
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text =
                        stringResource(
                            Res.string.feature_chats_group_promote_admin_description,
                            member.displayName
                        )
                )
                errorMessage?.let { message ->
                    Text(
                        text = message,
                        modifier = Modifier.padding(top = MaterialTheme.spacing.groupDetailsScreen.dialogErrorTopPadding),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            SparrowDialogAction(
                onClick = onApprove,
                content = {
                    if (isUpdating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Dimens.GroupDetailsScreen.verificationProgressSize),
                            strokeWidth = Dimens.Base.progressIndicatorStrokeWidth
                        )
                    } else {
                        Text(stringResource(Res.string.feature_chats_group_promote_admin_button))
                    }
                }
            )
        },
        dismissButton = {
            SparrowDialogAction(
                onClick = onDismiss,
                text = stringResource(Res.string.base_cancel),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

@Preview
@Composable
private fun PromoteDialogPreview() {
    SparrowTheme {
        PromoteDialog(
            member = GroupDetailsPreviewData.participant,
            isUpdating = false,
            errorMessage = null,
            onApprove = {},
            onDismiss = {}
        )
    }
}

@Composable
private fun RemoveDialog(
    member: GroupMemberVerificationUiState?,
    isRemoving: Boolean,
    errorMessage: String?,
    onApprove: () -> Unit,
    onDismiss: () -> Unit
) {
    member?.let {
        SparrowAlertDialog(
            isVisible = true,
            onDismissRequest = {},
            title = stringResource(Res.string.feature_chats_group_remove_member),
            text = {
                DestructiveGroupActionDescription(
                    description = stringResource(
                        Res.string.feature_chats_group_remove_member_description,
                        member.displayName
                    )
                )

                errorMessage?.let { message ->
                    Text(
                        text = message,
                        modifier = Modifier.padding(top = MaterialTheme.spacing.medium),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                SparrowDialogAction(
                    onClick = onApprove,
                    color = MaterialTheme.colorScheme.error,
                    content = {
                        if (isRemoving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(Dimens.GroupDetailsScreen.verificationProgressSize),
                                color = MaterialTheme.colorScheme.error,
                                strokeWidth = Dimens.Base.progressIndicatorStrokeWidth
                            )
                        } else {
                            Text(text = stringResource(Res.string.feature_chats_group_remove_member))
                        }
                    }
                )
            },
            dismissButton = {
                SparrowDialogAction(
                    onClick = onDismiss,
                    text = stringResource(Res.string.base_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
    }
}

@Preview
@Composable
private fun RemoveDialogPreview() {
    SparrowTheme {
        RemoveDialog(
            member = GroupDetailsPreviewData.participant,
            isRemoving = true,
            errorMessage = null,
            onApprove = {},
            onDismiss = {}
        )
    }
}
