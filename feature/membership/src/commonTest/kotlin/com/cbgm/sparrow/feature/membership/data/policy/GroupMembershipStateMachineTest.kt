package com.cbgm.sparrow.feature.membership.data.policy

import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.dto.GroupConversationStateDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupLeaveRequirementDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMemberProgressStatusDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPerspectiveDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GroupMembershipStateMachineTest {
    @Test
    fun stagedMemberWaitsWhileJoinRequestIsJoining() {
        val staged = listOf(membership(GroupMembershipStatusDto.STAGED))
        val joining = listOf(membership(GroupMembershipStatusDto.JOIN_REQUEST_SENT))

        assertEquals(
            GroupConversationStateDto.WAITING_FOR_MEMBERS,
            GroupMembershipStateMachine.conversationState(staged)
        )
        assertEquals(
            GroupConversationStateDto.JOINING,
            GroupMembershipStateMachine.conversationState(joining)
        )
    }

    @Test
    fun creatorIsReadyWhenAtLeastOneMemberIsActive() {
        val partiallyActive =
            listOf(
                membership(GroupMembershipStatusDto.ACTIVE, contactId = "contact-1"),
                membership(GroupMembershipStatusDto.WELCOME_SENT, contactId = "contact-2")
            )

        val fullyActive =
            listOf(
                membership(GroupMembershipStatusDto.ACTIVE, contactId = "contact-1"),
                membership(GroupMembershipStatusDto.ACTIVE, contactId = "contact-2")
            )

        assertEquals(
            GroupConversationStateDto.READY,
            GroupMembershipStateMachine.conversationState(partiallyActive)
        )
        assertEquals(
            GroupConversationStateDto.READY,
            GroupMembershipStateMachine.conversationState(fullyActive)
        )
    }

    @Test
    fun removedMembersNoLongerAffectConversationOrMemberProgress() {
        val memberships =
            listOf(
                membership(GroupMembershipStatusDto.ACTIVE, contactId = "contact-1"),
                membership(GroupMembershipStatusDto.REMOVED, contactId = "contact-2")
            )

        assertEquals(
            GroupConversationStateDto.READY,
            GroupMembershipStateMachine.conversationState(memberships)
        )
        assertEquals(
            listOf("contact-1"),
            GroupMembershipStateMachine.memberProgress(memberships).map { member -> member.contactId }
        )
    }

    @Test
    fun localRemovalEventBlocksOnlyTheRemovedRecipient() {
        val removed = listOf(membership(GroupMembershipStatusDto.REMOVED))

        assertEquals(
            GroupConversationStateDto.REMOVED,
            GroupMembershipStateMachine.conversationState(
                memberships = removed,
                isLocallyInactive = true
            )
        )
        assertEquals(
            GroupConversationStateDto.READY,
            GroupMembershipStateMachine.conversationState(
                memberships = removed,
                isLocallyInactive = false
            )
        )
    }

    @Test
    fun soleAdminMustPromoteWhenOtherMembersRemain() {
        val requirement =
            GroupMembershipStateMachine.leaveRequirement(
                isLocalAdmin = true,
                currentMemberContactIds = setOf("member-1", "member-2"),
                currentAdminContactIds = emptySet()
            )

        assertEquals(
            GroupLeaveRequirementDto.PromoteAdminFirst(setOf("member-1", "member-2")),
            requirement
        )
    }

    @Test
    fun adminCanLeaveWhenAnotherAdminRemainsOrGroupIsEmpty() {
        assertEquals(
            GroupLeaveRequirementDto.CanLeave,
            GroupMembershipStateMachine.leaveRequirement(
                isLocalAdmin = true,
                currentMemberContactIds = setOf("admin-2"),
                currentAdminContactIds = setOf("admin-2")
            )
        )
        assertEquals(
            GroupLeaveRequirementDto.CanLeave,
            GroupMembershipStateMachine.leaveRequirement(
                isLocalAdmin = true,
                currentMemberContactIds = emptySet(),
                currentAdminContactIds = emptySet()
            )
        )
    }

    @Test
    fun queuedLeaveRequestMakesConversationReadOnly() {
        val leaving = listOf(membership(GroupMembershipStatusDto.LEAVE_REQUESTED))

        assertEquals(
            GroupConversationStateDto.LEAVING,
            GroupMembershipStateMachine.conversationState(leaving)
        )
    }

    @Test
    fun ownerDeletionKeepsHistoryReadOnly() {
        val deleted = listOf(membership(GroupMembershipStatusDto.GROUP_DELETED))

        assertEquals(
            GroupConversationStateDto.DELETED,
            GroupMembershipStateMachine.conversationState(deleted)
        )
        assertEquals(emptyList(), GroupMembershipStateMachine.memberProgress(deleted))
    }

    @Test
    fun incomingMembershipEventsFollowOneExplicitStatePath() {
        val joinSent =
            GroupMembershipStateMachine.transition(
                GroupMembershipStatusDto.STAGED.name,
                GroupMembershipEvent.JOIN_REQUESTED
            )
        val waitingForActivation =
            GroupMembershipStateMachine.transition(
                joinSent.name,
                GroupMembershipEvent.WELCOME_RECEIVED
            )
        val active =
            GroupMembershipStateMachine.transition(
                waitingForActivation.name,
                GroupMembershipEvent.MEMBER_ACTIVATED
            )

        assertEquals(GroupMembershipStatusDto.JOIN_REQUEST_SENT, joinSent)
        assertEquals(GroupMembershipStatusDto.WAITING_FOR_ACTIVATION, waitingForActivation)
        assertEquals(GroupMembershipStatusDto.ACTIVE, active)
    }

    @Test
    fun outgoingMembershipEventsFollowOneExplicitStatePath() {
        val identityReady =
            GroupMembershipStateMachine.transition(
                GroupMembershipStatusDto.STAGED.name,
                GroupMembershipEvent.IDENTITY_CONFIRMED
            )
        val welcomeSent =
            GroupMembershipStateMachine.transition(
                identityReady.name,
                GroupMembershipEvent.WELCOME_SENT
            )
        val active =
            GroupMembershipStateMachine.transition(
                welcomeSent.name,
                GroupMembershipEvent.MEMBER_READY
            )

        assertEquals(GroupMembershipStatusDto.IDENTITY_READY, identityReady)
        assertEquals(GroupMembershipStatusDto.WELCOME_SENT, welcomeSent)
        assertEquals(GroupMembershipStatusDto.ACTIVE, active)
    }

    @Test
    fun stagedMembershipIsExposedAsPendingProgress() {
        val states =
            GroupMembershipStateMachine.memberProgress(
                listOf(membership(GroupMembershipStatusDto.STAGED))
            )

        assertEquals(1, states.size)
        assertEquals(GroupMemberProgressStatusDto.PENDING, states.single().status)
    }

    @Test
    fun joinSendFailureBecomesFailedMembership() {
        val joinSent =
            GroupMembershipStateMachine.transition(
                GroupMembershipStatusDto.STAGED.name,
                GroupMembershipEvent.JOIN_REQUESTED
            )
        val failed =
            GroupMembershipStateMachine.transition(
                joinSent.name,
                GroupMembershipEvent.JOIN_SEND_FAILED
            )

        assertEquals(GroupMembershipStatusDto.FAILED, failed)
    }

    @Test
    fun invalidMembershipTransitionFailsImmediately() {
        assertFailsWith<IllegalStateException> {
            GroupMembershipStateMachine.transition(
                GroupMembershipStatusDto.ACTIVE.name,
                GroupMembershipEvent.JOIN_REQUESTED
            )
        }
    }

    private fun membership(
        status: GroupMembershipStatusDto,
        contactId: String = "contact-1"
    ): GroupMembershipEntity =
        GroupMembershipEntity(
            membershipId = "membership-$contactId",
            sourceInvitationId = "invitation-$contactId",
            groupId = "group-1",
            contactId = contactId,
            perspective = GroupMembershipPerspectiveDto.OWNER.name,
            status = status.name,
            challenge = byteArrayOf(1),
            createdAtEpochMilliseconds = 100L,
            updatedAtEpochMilliseconds = 100L
        )
}
