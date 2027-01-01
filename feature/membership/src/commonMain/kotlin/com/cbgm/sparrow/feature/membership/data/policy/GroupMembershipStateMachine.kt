package com.cbgm.sparrow.feature.membership.data.policy

import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.dto.GroupConversationStateDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupLeaveRequirementDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMemberProgressDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMemberProgressStatusDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.domain.model.GroupConversationMembershipProjector
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberLifecycleSnapshot

internal enum class GroupMembershipEvent {
    JOIN_REQUESTED,
    JOIN_SEND_FAILED,
    IDENTITY_CONFIRMED,
    WELCOME_SENT,
    WELCOME_RECEIVED,
    MEMBER_READY,
    MEMBER_ACTIVATED,
    LEAVE_REQUESTED,
    REMOVE,
    GROUP_DELETED
}

/**
 * Single source of truth for the membership/security lifecycle.
 *
 * Invitation decisions are deliberately not represented here. A pending, accepted,
 * declined or expired invitation is owned by feature:invite. A membership row only
 * tracks the security/join attempt that can eventually become an active membership.
 */
internal object GroupMembershipStateMachine {
    fun transition(
        currentStatus: String,
        event: GroupMembershipEvent
    ): GroupMembershipStatusDto {
        val current = currentStatus.toGroupMembershipStatus()
        val next = nextStatus(current, event)
        check(next != null) {
            "Unsupported group membership transition: $current + $event"
        }
        return next
    }

    fun conversationState(
        memberships: List<GroupMembershipEntity>,
        isLocallyInactive: Boolean = false
    ): GroupConversationStateDto =
        GroupConversationStateDto.valueOf(
            GroupConversationMembershipProjector.project(
                memberships.map { membership -> membership.toLifecycleSnapshot() },
                isLocallyInactive
            ).state.name
        )

    fun leaveRequirement(
        isLocalAdmin: Boolean,
        currentMemberContactIds: Set<String>,
        currentAdminContactIds: Set<String>
    ): GroupLeaveRequirementDto =
        if (
            !isLocalAdmin ||
            currentMemberContactIds.isEmpty() ||
            currentAdminContactIds.isNotEmpty()
        ) {
            GroupLeaveRequirementDto.CanLeave
        } else {
            GroupLeaveRequirementDto.PromoteAdminFirst(currentMemberContactIds)
        }

    fun memberProgress(memberships: List<GroupMembershipEntity>): List<GroupMemberProgressDto> =
        GroupConversationMembershipProjector
            .project(memberships.map { membership -> membership.toLifecycleSnapshot() }, isLocallyInactive = false)
            .memberProgress
            .map { progress ->
                GroupMemberProgressDto(
                    contactId = progress.contactId,
                    status = GroupMemberProgressStatusDto.valueOf(progress.status.name)
                )
            }

    private fun GroupMembershipEntity.toLifecycleSnapshot(): GroupMemberLifecycleSnapshot =
        GroupMemberLifecycleSnapshot(
            contactId = contactId,
            sourceInvitationId = sourceInvitationId,
            status = status,
            createdAtEpochMilliseconds = createdAtEpochMilliseconds
        )

    private fun nextStatus(
        current: GroupMembershipStatusDto,
        event: GroupMembershipEvent
    ): GroupMembershipStatusDto? =
        when (event) {
            GroupMembershipEvent.JOIN_REQUESTED ->
                GroupMembershipStatusDto.JOIN_REQUEST_SENT.takeIf {
                    current == GroupMembershipStatusDto.STAGED
                }

            GroupMembershipEvent.JOIN_SEND_FAILED ->
                GroupMembershipStatusDto.FAILED.takeIf {
                    current == GroupMembershipStatusDto.JOIN_REQUEST_SENT
                }

            GroupMembershipEvent.IDENTITY_CONFIRMED ->
                GroupMembershipStatusDto.IDENTITY_READY.takeIf {
                    current == GroupMembershipStatusDto.STAGED
                }

            GroupMembershipEvent.WELCOME_SENT ->
                GroupMembershipStatusDto.WELCOME_SENT.takeIf {
                    current == GroupMembershipStatusDto.IDENTITY_READY
                }

            GroupMembershipEvent.WELCOME_RECEIVED ->
                GroupMembershipStatusDto.WAITING_FOR_ACTIVATION.takeIf {
                    current == GroupMembershipStatusDto.JOIN_REQUEST_SENT
                }

            GroupMembershipEvent.MEMBER_READY ->
                GroupMembershipStatusDto.ACTIVE.takeIf {
                    current == GroupMembershipStatusDto.WELCOME_SENT
                }

            GroupMembershipEvent.MEMBER_ACTIVATED ->
                GroupMembershipStatusDto.ACTIVE.takeIf {
                    current == GroupMembershipStatusDto.WAITING_FOR_ACTIVATION
                }

            GroupMembershipEvent.LEAVE_REQUESTED ->
                GroupMembershipStatusDto.LEAVE_REQUESTED.takeIf {
                    current !in TERMINAL_STATUSES
                }

            GroupMembershipEvent.REMOVE ->
                GroupMembershipStatusDto.REMOVED.takeIf {
                    current != GroupMembershipStatusDto.REMOVED &&
                        current != GroupMembershipStatusDto.GROUP_DELETED
                }

            GroupMembershipEvent.GROUP_DELETED ->
                GroupMembershipStatusDto.GROUP_DELETED.takeIf {
                    current != GroupMembershipStatusDto.GROUP_DELETED
                }
        }

    private fun String.toGroupMembershipStatus(): GroupMembershipStatusDto =
        GroupMembershipStatusDto.entries.firstOrNull { status -> status.name == this }
            ?: error("Unknown group membership status: $this")

    private val TERMINAL_STATUSES =
        setOf(
            GroupMembershipStatusDto.FAILED,
            GroupMembershipStatusDto.REMOVED,
            GroupMembershipStatusDto.GROUP_DELETED
        )
}
