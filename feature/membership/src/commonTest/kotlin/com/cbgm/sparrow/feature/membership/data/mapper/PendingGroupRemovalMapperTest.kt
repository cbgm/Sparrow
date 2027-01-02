package com.cbgm.sparrow.feature.membership.data.mapper
import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPerspectiveDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemoval
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PendingGroupRemovalMapperTest {
    private val ownerKey = ByteArray(32) { 7 }
    private val challenge = ByteArray(32) { 3 }
    private val membership = GroupMembershipEntity(
        membershipId = "membership",
        sourceInvitationId = "invitation",
        groupId = "group",
        contactId = "inviter",
        perspective = GroupMembershipPerspectiveDto.MEMBER.name,
        status = GroupMembershipStatusDto.STAGED.name,
        challenge = challenge,
        ownerSigningPublicKey = ownerKey,
        createdAtEpochMilliseconds = 1L,
        updatedAtEpochMilliseconds = 1L
    )
    private val removal = GroupMemberRemoval(
        packetId = "removal",
        invitationId = "invitation",
        groupId = "group",
        epoch = 0,
        challenge = challenge,
        removedMemberSigningPublicKey = byteArrayOf(),
        removedAtEpochMilliseconds = 2L,
        ownerSignature = byteArrayOf(1)
    )

    @Test
    fun pendingRemovalUsesInvitationKeyWithoutAContactIdentityRecord() {
        for (status in listOf(GroupMembershipStatusDto.STAGED, GroupMembershipStatusDto.JOIN_REQUEST_SENT)) {
            val key = PendingGroupRemovalMapper.signingKey(removal, "inviter", membership.copy(status = status.name))
            assertContentEquals(ownerKey, key)
        }
    }

    @Test
    fun removalMustMatchTheInvitationGroupSenderAndChallenge() {
        val invalidRows = listOf(
            membership.copy(sourceInvitationId = "other-invitation"),
            membership.copy(groupId = "other-group"),
            membership.copy(contactId = "other-contact"),
            membership.copy(challenge = byteArrayOf(99)),
            membership.copy(perspective = GroupMembershipPerspectiveDto.OWNER.name)
        )
        invalidRows.forEach { row ->
            assertFailsWith<IllegalStateException> { PendingGroupRemovalMapper.signingKey(removal, "inviter", row) }
        }
    }

    @Test
    fun epochZeroCannotRemoveAnInstalledMembership() {
        for (status in listOf(
            GroupMembershipStatusDto.WAITING_FOR_ACTIVATION,
            GroupMembershipStatusDto.ACTIVE,
            GroupMembershipStatusDto.LEAVE_REQUESTED,
            GroupMembershipStatusDto.WELCOME_SENT
        )) {
            assertFailsWith<IllegalStateException> {
                PendingGroupRemovalMapper.signingKey(removal, "inviter", membership.copy(status = status.name))
            }
        }
    }

    @Test
    fun unknownOrAlreadyRemovedInvitationIsNotApplicable() {
        assertEquals(null, PendingGroupRemovalMapper.signingKey(removal, "inviter", null))
        assertEquals(
            null,
            PendingGroupRemovalMapper.signingKey(
                removal,
                "inviter",
                membership.copy(status = GroupMembershipStatusDto.REMOVED.name, ownerSigningPublicKey = null)
            )
        )
    }

    @Test
    fun pendingInvitationWithoutAPinnedKeyIsRejected() {
        for (key in listOf(null, byteArrayOf())) {
            assertFailsWith<IllegalStateException> {
                PendingGroupRemovalMapper.signingKey(removal, "inviter", membership.copy(ownerSigningPublicKey = key))
            }
        }
    }

    @Test
    fun returnedKeyCannotMutateTheStoredInvitationIdentity() {
        val resolved = PendingGroupRemovalMapper.signingKey(removal, "inviter", membership)!!
        resolved.fill(0)
        assertContentEquals(ByteArray(32) { 7 }, membership.ownerSigningPublicKey)
    }
}
