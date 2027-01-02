package com.cbgm.sparrow.feature.membership.data.mapper

import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.dto.GroupConversationStateDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupLeaveRequirementDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMemberProgressStatusDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipEventDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPerspectiveDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GroupMembershipStatusMapperTest {
    @Test
    fun stagedMemberWaitsWhileJoinRequestIsJoining() {
        val staged = listOf(membership(GroupMembershipStatusDto.STAGED))
        val joining = listOf(membership(GroupMembershipStatusDto.JOIN_REQUEST_SENT))

        assertEquals(
            GroupConversationStateDto.WAITING_FOR_MEMBERS,
            GroupMembershipStatusMapper.conversationState(staged)
        )
        assertEquals(
            GroupConversationStateDto.JOINING,
            GroupMembershipStatusMapper.conversationState(joining)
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
            GroupMembershipStatusMapper.conversationState(partiallyActive)
        )
        assertEquals(
            GroupConversationStateDto.READY,
            GroupMembershipStatusMapper.conversationState(fullyActive)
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
            GroupMembershipStatusMapper.conversationState(memberships)
        )
        assertEquals(
            listOf("contact-1"),
            GroupMembershipStatusMapper.memberProgress(memberships).map { member -> member.contactId }
        )
    }

    @Test
    fun localRemovalEventBlocksOnlyTheRemovedRecipient() {
        val removed = listOf(membership(GroupMembershipStatusDto.REMOVED))

        assertEquals(
            GroupConversationStateDto.REMOVED,
            GroupMembershipStatusMapper.conversationState(
                memberships = removed,
                isLocallyInactive = true
            )
        )
        assertEquals(
            GroupConversationStateDto.READY,
            GroupMembershipStatusMapper.conversationState(
                memberships = removed,
                isLocallyInactive = false
            )
        )
    }

    @Test
    fun soleAdminMustPromoteWhenOtherMembersRemain() {
        val requirement =
            GroupMembershipStatusMapper.leaveRequirement(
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
            GroupMembershipStatusMapper.leaveRequirement(
                isLocalAdmin = true,
                currentMemberContactIds = setOf("admin-2"),
                currentAdminContactIds = setOf("admin-2")
            )
        )
        assertEquals(
            GroupLeaveRequirementDto.CanLeave,
            GroupMembershipStatusMapper.leaveRequirement(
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
            GroupMembershipStatusMapper.conversationState(leaving)
        )
    }

    @Test
    fun ownerDeletionKeepsHistoryReadOnly() {
        val deleted = listOf(membership(GroupMembershipStatusDto.GROUP_DELETED))

        assertEquals(
            GroupConversationStateDto.DELETED,
            GroupMembershipStatusMapper.conversationState(deleted)
        )
        assertEquals(emptyList(), GroupMembershipStatusMapper.memberProgress(deleted))
    }

    @Test
    fun incomingMembershipEventsFollowOneExplicitStatePath() {
        val joinSent =
            GroupMembershipStatusMapper.transition(
                GroupMembershipStatusDto.STAGED.name,
                GroupMembershipEventDto.JOIN_REQUESTED
            )
        val waitingForActivation =
            GroupMembershipStatusMapper.transition(
                joinSent.name,
                GroupMembershipEventDto.WELCOME_RECEIVED
            )
        val active =
            GroupMembershipStatusMapper.transition(
                waitingForActivation.name,
                GroupMembershipEventDto.MEMBER_ACTIVATED
            )

        assertEquals(GroupMembershipStatusDto.JOIN_REQUEST_SENT, joinSent)
        assertEquals(GroupMembershipStatusDto.WAITING_FOR_ACTIVATION, waitingForActivation)
        assertEquals(GroupMembershipStatusDto.ACTIVE, active)
    }

    @Test
    fun outgoingMembershipEventsFollowOneExplicitStatePath() {
        val identityReady =
            GroupMembershipStatusMapper.transition(
                GroupMembershipStatusDto.STAGED.name,
                GroupMembershipEventDto.IDENTITY_CONFIRMED
            )
        val welcomeSent =
            GroupMembershipStatusMapper.transition(
                identityReady.name,
                GroupMembershipEventDto.WELCOME_SENT
            )
        val active =
            GroupMembershipStatusMapper.transition(
                welcomeSent.name,
                GroupMembershipEventDto.MEMBER_READY
            )

        assertEquals(GroupMembershipStatusDto.IDENTITY_READY, identityReady)
        assertEquals(GroupMembershipStatusDto.WELCOME_SENT, welcomeSent)
        assertEquals(GroupMembershipStatusDto.ACTIVE, active)
    }

    @Test
    fun stagedMembershipIsExposedAsPendingProgress() {
        val states =
            GroupMembershipStatusMapper.memberProgress(
                listOf(membership(GroupMembershipStatusDto.STAGED))
            )

        assertEquals(1, states.size)
        assertEquals(GroupMemberProgressStatusDto.PENDING, states.single().status)
    }

    @Test
    fun joinSendFailureBecomesFailedMembership() {
        val joinSent =
            GroupMembershipStatusMapper.transition(
                GroupMembershipStatusDto.STAGED.name,
                GroupMembershipEventDto.JOIN_REQUESTED
            )
        val failed =
            GroupMembershipStatusMapper.transition(
                joinSent.name,
                GroupMembershipEventDto.JOIN_SEND_FAILED
            )

        assertEquals(GroupMembershipStatusDto.FAILED, failed)
    }

    @Test
    fun invalidMembershipTransitionFailsImmediately() {
        assertFailsWith<IllegalStateException> {
            GroupMembershipStatusMapper.transition(
                GroupMembershipStatusDto.ACTIVE.name,
                GroupMembershipEventDto.JOIN_REQUESTED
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
