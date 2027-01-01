package com.cbgm.sparrow.feature.membership.data.policy

import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPerspectiveDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.protocol.packet.GroupMemberRemovedPacket
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PendingGroupRemovalPolicyTest {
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
    private val packet = GroupMemberRemovedPacket(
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
            val key = PendingGroupRemovalPolicy.signingKey(packet, "inviter", membership.copy(status = status.name))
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
            assertFailsWith<IllegalStateException> { PendingGroupRemovalPolicy.signingKey(packet, "inviter", row) }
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
                PendingGroupRemovalPolicy.signingKey(packet, "inviter", membership.copy(status = status.name))
            }
        }
    }

    @Test
    fun unknownOrAlreadyRemovedInvitationIsNotApplicable() {
        assertEquals(null, PendingGroupRemovalPolicy.signingKey(packet, "inviter", null))
        assertEquals(
            null,
            PendingGroupRemovalPolicy.signingKey(
                packet,
                "inviter",
                membership.copy(status = GroupMembershipStatusDto.REMOVED.name, ownerSigningPublicKey = null)
            )
        )
    }

    @Test
    fun pendingInvitationWithoutAPinnedKeyIsRejected() {
        for (key in listOf(null, byteArrayOf())) {
            assertFailsWith<IllegalStateException> {
                PendingGroupRemovalPolicy.signingKey(packet, "inviter", membership.copy(ownerSigningPublicKey = key))
            }
        }
    }

    @Test
    fun returnedKeyCannotMutateTheStoredInvitationIdentity() {
        val resolved = PendingGroupRemovalPolicy.signingKey(packet, "inviter", membership)!!
        resolved.fill(0)
        assertContentEquals(ByteArray(32) { 7 }, membership.ownerSigningPublicKey)
    }
}
