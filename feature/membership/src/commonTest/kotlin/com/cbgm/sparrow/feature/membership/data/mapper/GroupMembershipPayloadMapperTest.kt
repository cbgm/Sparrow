package com.cbgm.sparrow.feature.membership.data.mapper
import com.cbgm.sparrow.core.packet.ProtocolVersion
import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.core.packet.profile.ProfilePicturePayload
import com.cbgm.sparrow.feature.membership.domain.model.GroupConversationDeletion
import com.cbgm.sparrow.feature.membership.domain.model.GroupInvite
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteDecline
import com.cbgm.sparrow.feature.membership.domain.model.GroupJoinRequest
import com.cbgm.sparrow.feature.membership.domain.model.GroupMember
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemoval
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipChange
import com.cbgm.sparrow.feature.membership.domain.model.GroupReadyAcknowledgement
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse

class GroupMembershipPayloadMapperTest {
    private val mapper = GroupMembershipPayloadMapper()

    @Test
    fun invitationEncodingIgnoresSignatureAndBindsBothIdentities() {
        val invite =
            GroupInvite(
                packetId = "group-invite-1",
                version = ProtocolVersion.CURRENT,
                invitationId = "invite-1",
                groupId = "group-1",
                title = "Friends",
                createdAtEpochMilliseconds = 100L,
                expiresAtEpochMilliseconds = 200L,
                profilePicture = ProfilePictureMetadata(),
                challenge = byteArrayOf(1),
                ownerEncryptionPublicKey = byteArrayOf(2),
                ownerSigningPublicKey = byteArrayOf(3),
                ownerSignature = byteArrayOf(4)
            )
        val joinRequest =
            GroupJoinRequest(
                packetId = "group-join-1",
                version = ProtocolVersion.CURRENT,
                invitationId = invite.invitationId,
                groupId = invite.groupId,
                profilePicture = ProfilePictureMetadata(),
                challenge = invite.challenge,
                memberEncryptionPublicKey = byteArrayOf(5),
                memberSigningPublicKey = byteArrayOf(6),
                memberSignature = byteArrayOf(7)
            )

        assertContentEquals(
            mapper.encodeInvite(invite),
            mapper.encodeInvite(invite.copy(ownerSignature = byteArrayOf(99)))
        )
        assertFalse(mapper.encodeInvite(invite).contentEquals(mapper.encodeInvite(invite.copy(challenge = byteArrayOf(9)))))
        assertContentEquals(
            mapper.encodeJoinRequest(joinRequest),
            mapper.encodeJoinRequest(joinRequest.copy(memberSignature = byteArrayOf(99)))
        )
        assertFalse(
            mapper
                .encodeJoinRequest(joinRequest)
                .contentEquals(mapper.encodeJoinRequest(joinRequest.copy(memberSigningPublicKey = byteArrayOf(8))))
        )
        assertFalse(
            mapper
                .encodeInvite(invite)
                .contentEquals(
                    mapper.encodeInvite(
                        invite.copy(
                            profilePicture =
                                ProfilePictureMetadata(
                                    changedAtEpochMilliseconds = 10L,
                                    hasPicture = true,
                                    payload = ProfilePicturePayload(byteArrayOf(10))
                                )
                        )
                    )
                )
        )
        assertFalse(
            mapper
                .encodeJoinRequest(joinRequest)
                .contentEquals(
                    mapper.encodeJoinRequest(
                        joinRequest.copy(
                            profilePicture = ProfilePictureMetadata(changedAtEpochMilliseconds = 11L, hasPicture = false)
                        )
                    )
                )
        )
    }

    @Test
    fun deletionEncodingIgnoresSignatureAndBindsDeletionMetadata() {
        val deletion =
            GroupConversationDeletion(
                packetId = "group-conversation-deleted-invite-1",
                invitationId = "invite-1",
                groupId = "group-1",
                epoch = 2,
                challenge = byteArrayOf(1),
                deletedAtEpochMilliseconds = 300L,
                ownerSignature = byteArrayOf(2)
            )

        assertContentEquals(
            mapper.encodeConversationDeleted(deletion),
            mapper.encodeConversationDeleted(deletion.copy(ownerSignature = byteArrayOf(99)))
        )
        assertFalse(
            mapper
                .encodeConversationDeleted(deletion)
                .contentEquals(mapper.encodeConversationDeleted(deletion.copy(deletedAtEpochMilliseconds = 301L)))
        )
    }

    @Test
    fun welcomeEncodingIsDeterministicAndBindsMembership() {
        val welcome = createWelcome()

        assertContentEquals(
            mapper.encodeWelcome(welcome),
            mapper.encodeWelcome(welcome.copy(ownerSignature = byteArrayOf(99)))
        )
        assertFalse(
            mapper
                .encodeWelcome(welcome)
                .contentEquals(
                    mapper.encodeWelcome(
                        welcome.copy(
                            members =
                                welcome.members.mapIndexed { index, member ->
                                    if (index == 1) member.copy(role = "OWNER") else member
                                }
                        )
                    )
                )
        )
        assertFalse(
            mapper
                .encodeWelcome(welcome)
                .contentEquals(
                    mapper.encodeWelcome(
                        welcome.copy(
                            membershipChange =
                                GroupMembershipChange(
                                    reason = GroupMemberRemoval.REASON_MEMBER_LEFT,
                                    memberSigningPublicKey = byteArrayOf(4)
                                )
                        )
                    )
                )
        )
    }

    @Test
    fun responseEncodingIgnoresSignatureAndBindsWelcome() {
        val decline =
            GroupInviteDecline(
                packetId = "decline-1",
                version = ProtocolVersion.CURRENT,
                invitationId = "invite-1",
                groupId = "group-1",
                challenge = byteArrayOf(1),
                memberSigningPublicKey = byteArrayOf(2),
                memberSignature = byteArrayOf(3)
            )
        val ready =
            GroupReadyAcknowledgement(
                packetId = "ready-1",
                groupId = "group-1",
                epoch = 1,
                welcomePacketId = "welcome-1",
                keyConfirmation = byteArrayOf(5),
                memberSignature = byteArrayOf(4)
            )

        assertContentEquals(
            mapper.encodeInviteDeclined(decline),
            mapper.encodeInviteDeclined(decline.copy(memberSignature = byteArrayOf(99)))
        )
        assertFalse(
            mapper.encodeInviteDeclined(decline).contentEquals(mapper.encodeInviteDeclined(decline.copy(challenge = byteArrayOf(9))))
        )
        assertContentEquals(
            mapper.encodeReadyAcknowledgement(ready),
            mapper.encodeReadyAcknowledgement(ready.copy(memberSignature = byteArrayOf(99)))
        )
        assertFalse(
            mapper
                .encodeReadyAcknowledgement(ready)
                .contentEquals(mapper.encodeReadyAcknowledgement(ready.copy(welcomePacketId = "welcome-2")))
        )
        assertFalse(
            mapper
                .encodeReadyAcknowledgement(ready)
                .contentEquals(mapper.encodeReadyAcknowledgement(ready.copy(keyConfirmation = byteArrayOf(6))))
        )
    }

    @Test
    fun messageEncodingBindsEpochTimestampNonceAndCiphertext() {
        val associatedData =
            mapper.encodeMessageAssociatedData(
                version = 1,
                groupId = "group-1",
                epoch = 2,
                messageId = "message-1",
                sentAtEpochMilliseconds = 123L
            )
        val signature =
            mapper.encodeMessageSignature(
                associatedData = associatedData,
                nonce = byteArrayOf(1, 2),
                ciphertext = byteArrayOf(3, 4)
            )
        val changedEpoch =
            mapper.encodeMessageAssociatedData(
                version = 1,
                groupId = "group-1",
                epoch = 3,
                messageId = "message-1",
                sentAtEpochMilliseconds = 123L
            )
        val changedProfile =
            mapper.encodeMessageAssociatedData(
                version = 1,
                groupId = "group-1",
                epoch = 2,
                messageId = "message-1",
                sentAtEpochMilliseconds = 123L,
                profilePicture =
                    ProfilePictureMetadata(
                        changedAtEpochMilliseconds = 10L,
                        hasPicture = true,
                        payload = ProfilePicturePayload(byteArrayOf(7))
                    )
            )
        val changedCiphertext =
            mapper.encodeMessageSignature(
                associatedData = associatedData,
                nonce = byteArrayOf(1, 2),
                ciphertext = byteArrayOf(3, 5)
            )

        assertFalse(associatedData.contentEquals(changedEpoch))
        assertFalse(associatedData.contentEquals(changedProfile))
        assertFalse(signature.contentEquals(changedCiphertext))
    }

    private fun createWelcome(): GroupWelcome =
        GroupWelcome(
            packetId = "welcome-1",
            groupId = "group-1",
            title = "Security",
            createdAtEpochMilliseconds = 123L,
            epoch = 1,
            members =
                listOf(
                    GroupMember(
                        displayName = null,
                        encryptionPublicKey = byteArrayOf(1),
                        signingPublicKey = byteArrayOf(2),
                        role = "OWNER",
                        phoneNumber = "+491"
                    ),
                    GroupMember(
                        displayName = "Member",
                        encryptionPublicKey = byteArrayOf(3),
                        signingPublicKey = byteArrayOf(4),
                        role = "MEMBER",
                        phoneNumber = "+492"
                    )
                ),
            wrappedGroupKey = byteArrayOf(5, 6),
            ownerSignature = byteArrayOf(7, 8)
        )
}
