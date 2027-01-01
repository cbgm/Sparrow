package com.cbgm.sparrow.feature.membership.domain.repository

import com.cbgm.sparrow.feature.membership.domain.model.GroupAdministrationState
import com.cbgm.sparrow.feature.membership.domain.model.GroupCommittedMemberRemoval
import com.cbgm.sparrow.feature.membership.domain.model.GroupConversationMembershipSnapshot
import com.cbgm.sparrow.feature.membership.domain.model.GroupIncomingWelcomeAuthorization
import com.cbgm.sparrow.feature.membership.domain.model.GroupInvitationTarget
import com.cbgm.sparrow.feature.membership.domain.model.GroupLeaveRequirement
import com.cbgm.sparrow.feature.membership.domain.model.GroupLocalMembershipEnd
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPhoneNumberUpdate
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPromotionResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemovalResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.GroupMessageMembershipAccess
import com.cbgm.sparrow.feature.membership.domain.model.GroupMetadataMessageSender
import com.cbgm.sparrow.feature.membership.domain.model.GroupMetadataSendContext
import com.cbgm.sparrow.feature.membership.domain.model.GroupTransportRoutingMember
import com.cbgm.sparrow.feature.membership.domain.model.GroupVerificationMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.feature.membership.domain.model.MembershipVerificationSnapshot
import com.cbgm.sparrow.protocol.packet.GroupConversationDeletedPacket
import com.cbgm.sparrow.protocol.packet.GroupLeaveRequestPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivatedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivationAcknowledgementPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberPhoneNumberChangedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberRemovedPacket
import com.cbgm.sparrow.protocol.packet.GroupReadyAcknowledgementPacket
import kotlinx.coroutines.flow.Flow

interface GroupMembershipRepository {
    /** One coherent Membership-owned read for group-verification checks/projection. */
    suspend fun getVerificationMembershipContext(groupId: String): Result<GroupVerificationMembershipContext>

    suspend fun authorizeIncomingWelcome(
        groupId: String,
        senderContactId: String,
        packetId: String,
        epoch: Int
    ): Result<GroupIncomingWelcomeAuthorization?>

    /** Sends an acknowledged welcome using Membership's installed epoch key and packet encoder. */
    suspend fun createGroupReadyAcknowledgement(
        groupId: String,
        epoch: Int,
        welcomePacketId: String,
        localIdentity: LocalGroupIdentity
    ): Result<GroupReadyAcknowledgementPacket>

    suspend fun completeIncomingWelcome(
        groupId: String,
        senderContactId: String,
        isFirstWelcome: Boolean,
        removedContactIds: Set<String>,
        persistedAt: Long
    ): Result<Unit>

    suspend fun authorizeIncomingActivation(
        packet: GroupMemberActivatedPacket,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray,
        transportMode: String,
        localIdentity: LocalGroupIdentity
    ): Result<Boolean>

    suspend fun applyIncomingActivation(
        packet: GroupMemberActivatedPacket,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray,
        transportMode: String,
        memberContactId: String?,
        receivedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<Boolean>

    suspend fun createGroupActivationAcknowledgement(
        packet: GroupMemberActivatedPacket,
        acknowledgedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberActivationAcknowledgementPacket>

    suspend fun authorizeIncomingGroupRemoval(
        packet: GroupMemberRemovedPacket,
        senderContactId: String,
        localIdentity: LocalGroupIdentity
    ): Result<Boolean>

    suspend fun completeIncomingGroupRemoval(packet: GroupMemberRemovedPacket): Result<Unit>

    suspend fun authorizeIncomingGroupDeletion(
        packet: GroupConversationDeletedPacket,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray
    ): Result<Unit>

    suspend fun completeIncomingGroupDeletion(
        packet: GroupConversationDeletedPacket,
        ownerContactId: String
    ): Result<Unit>

    suspend fun receiveReadyAcknowledgement(
        memberContactId: String,
        packet: GroupReadyAcknowledgementPacket,
        receivedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<Unit>

    suspend fun receiveMemberActivationAcknowledgement(
        packet: GroupMemberActivationAcknowledgementPacket,
        acknowledgingContactId: String,
        transportMode: String,
        localIdentity: LocalGroupIdentity
    ): Result<Unit>

    suspend fun receiveLeaveRequest(
        memberContactId: String,
        packet: GroupLeaveRequestPacket,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberRemovalResult>

    /** Tells the admins of the user's groups its new number; returns the groups the user administers. */
    suspend fun announcePhoneNumber(
        phoneNumber: String,
        changedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<List<String>>

    suspend fun updateOwnPhoneNumber(
        groupId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<Unit>

    suspend fun receiveMemberPhoneNumber(
        memberContactId: String,
        packet: GroupMemberPhoneNumberChangedPacket,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberPhoneNumberUpdate?>

    suspend fun resolveMetadataMessageSender(
        groupId: String,
        epoch: Int,
        signingPublicKey: ByteArray
    ): Result<GroupMetadataMessageSender>

    suspend fun wasGroupDeleted(groupId: String): Result<Boolean>

    suspend fun inspectMessageAccess(groupId: String): Result<GroupMessageMembershipAccess>

    /** Pending invitations into [groupId] and whether the device is a live member of it. */
    suspend fun inspectInvitationTarget(groupId: String): Result<GroupInvitationTarget>

    /** Resolves a pinned message sender against the current group epoch.
     * A missing remote member key returns null so Chats can use a known contact identity.
     */
    suspend fun resolvePinnedSenderSigningKey(
        groupId: String,
        isMine: Boolean,
        senderContactId: String?
    ): Result<ByteArray?>

    /** Key lookup for a pre-authorized outbound recipient. A removal packet may require
     * the recipient's last installed epoch key rather than the current epoch key.
     * Missing keys return null; no unencrypted fallback is permitted by the caller.
     */
    suspend fun resolveTransportEncryptionPublicKey(
        groupId: String,
        contactId: String,
        useLatestMemberKey: Boolean
    ): Result<ByteArray?>

    /** Null if the group security state does not exist; empty list if it exists with no keys. */
    suspend fun getCurrentTransportRoutingMembers(groupId: String): Result<List<GroupTransportRoutingMember>?>

    /** Current-epoch keys across groups in Membership's persisted ordering. */
    suspend fun getAllCurrentTransportRoutingMembers(): Result<List<GroupTransportRoutingMember>>

    suspend fun getCurrentEpoch(groupId: String): Result<Int>

    /** Null while no welcome installed the group's security state. */
    suspend fun findCurrentEpoch(groupId: String): Result<Int?>

    /** Read-only Membership authorization for outbound group metadata packets. */
    suspend fun authorizeMetadataSend(
        groupId: String,
        localSigningPublicKey: ByteArray,
        action: String,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMetadataSendContext>

    /** Returns false for a stale epoch; rejects future epochs or unauthorized signers. */
    suspend fun authorizeMetadataReceive(
        groupId: String,
        epoch: Int,
        contactId: String,
        adminSigningPublicKey: ByteArray,
        action: String
    ): Result<Boolean>

    fun observeAdministration(groupId: String): Flow<GroupAdministrationState>

    fun observeVerificationSnapshot(groupId: String): Flow<MembershipVerificationSnapshot>

    /** Members and membership lifecycle of a group, for rendering the conversation. */
    fun observeConversationMembership(groupId: String): Flow<GroupConversationMembershipSnapshot>

    /** The removal of [contactId] the local admin already committed; null when it still has to be done. */
    suspend fun findCommittedRemoval(groupId: String, contactId: String): Result<GroupCommittedMemberRemoval?>

    suspend fun removeMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberRemovalResult>

    suspend fun promoteMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberPromotionResult>

    /** Gives the group a key the departed admin does not know; a no-op unless this device is the admin on [expectedEpoch]. */
    suspend fun rotateAfterAdminLeft(
        groupId: String,
        expectedEpoch: Int,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<Unit>

    suspend fun transferAdminAndLeave(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupLocalMembershipEnd>

    suspend fun getLeaveRequirement(groupId: String): Result<GroupLeaveRequirement>

    suspend fun leave(
        groupId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupLocalMembershipEnd>

    suspend fun delete(
        groupId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<Long>
}
