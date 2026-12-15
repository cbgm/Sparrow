package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.util.phone.LocalPhoneNumberSource
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.database.entity.GroupMemberKeyEntity
import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.GroupMembershipEvent
import com.cbgm.sparrow.feature.membership.data.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.data.GroupMembershipStateMachine
import com.cbgm.sparrow.feature.membership.data.model.GroupMembershipPerspective
import com.cbgm.sparrow.feature.membership.data.model.GroupMembershipStatus
import com.cbgm.sparrow.feature.membership.data.protocol.GroupMembershipPacketProtocol
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemovalReason
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemovalResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupSigner
import com.cbgm.sparrow.protocol.outbox.ProtocolOutbox
import com.cbgm.sparrow.protocol.packet.GroupLeaveRequestPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberRemovedPacket
import com.cbgm.sparrow.protocol.packet.GroupMembershipChangePayload

@Suppress("LongParameterList")
internal class GroupMemberRemovalDataSource(
    private val membershipStore: GroupMembershipStoreDataSource,
    private val localPhoneNumberSource: LocalPhoneNumberSource,
    private val protocolOutbox: ProtocolOutbox,
    private val membershipPacketProtocol: GroupMembershipPacketProtocol,
    private val groupEpochSecurity: GroupEpochSecurityDataSource,
    private val securityStore: GroupSecurityStoreDataSource,
    private val membershipLock: GroupMembershipLock,
    private val epochDataSource: GroupEpochDataSource
) {
    suspend fun removeMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        signer: LocalGroupSigner
    ): Result<GroupMemberRemovalResult> =
        removeWithReason(
            groupId = groupId,
            contactId = contactId,
            reason = GroupMemberRemovedPacket.REASON_REMOVED_BY_OWNER,
            context = context,
            signer = signer
        )

    suspend fun receiveLeaveRequest(
        memberContactId: String,
        packet: GroupLeaveRequestPacket,
        context: GroupMembershipContext,
        signer: LocalGroupSigner
    ): Result<GroupMemberRemovalResult> =
        runCatching {
            membershipLock.withLock {
                val currentEpoch =
                    securityStore.findOwnedGroupEpoch(packet.groupId)
                        ?: error("Active group security state was not found")
                check(packet.epoch <= currentEpoch) {
                    "Group leave request references a future group epoch"
                }
                val memberKey = requireCurrentMemberKey(packet.groupId, memberContactId)
                check(memberKey.signingPublicKey.contentEquals(packet.memberSigningPublicKey)) {
                    "Group leave request signing identity does not match the member"
                }
                membershipPacketProtocol
                    .verifyLeaveRequest(
                        packet = packet,
                        expectedMemberSigningPublicKey = memberKey.signingPublicKey
                    ).getOrThrow()

                removeMemberLocked(
                    groupId = packet.groupId,
                    contactId = memberContactId,
                    reason = GroupMemberRemovedPacket.REASON_MEMBER_LEFT,
                    context = context,
                    signer = signer
                )
            }
        }

    private suspend fun removeWithReason(
        groupId: String,
        contactId: String,
        reason: String,
        context: GroupMembershipContext,
        signer: LocalGroupSigner
    ): Result<GroupMemberRemovalResult> =
        runCatching {
            require(groupId.isNotBlank()) { "Group ID must not be blank" }
            require(contactId.isNotBlank()) { "Contact ID must not be blank" }
            membershipLock.withLock {
                removeMemberLocked(groupId, contactId, reason, context, signer = signer)
            }
        }

    private suspend fun removeMemberLocked(
        groupId: String,
        contactId: String,
        reason: String,
        context: GroupMembershipContext,
        signer: LocalGroupSigner
    ): GroupMemberRemovalResult {
        val removal = loadMemberRemoval(groupId, contactId)
        val removalEpoch = rotateForRemovalIfNeeded(groupId, contactId, reason, removal, context, signer = signer)
        sendMemberRemovalPacket(groupId, contactId, reason, removalEpoch, removal, signer = signer)
        markMembershipRemoved(removal.membership, removal.removedAt)
        return GroupMemberRemovalResult(
            groupId = groupId,
            contactId = contactId,
            epoch = removalEpoch,
            eventId = removal.referenceId,
            updatedAtEpochMilliseconds = removal.removedAt,
            reason =
                if (reason == GroupMemberRemovedPacket.REASON_MEMBER_LEFT) {
                    GroupMemberRemovalReason.LEFT
                } else {
                    GroupMemberRemovalReason.REMOVED
                }
        )
    }

    private suspend fun loadMemberRemoval(
        groupId: String,
        contactId: String
    ): MemberRemovalDto {
        securityStore.findOwnedGroupEpoch(groupId)
        val currentMemberKey = currentMemberKey(groupId, contactId)
        val membership =
            membershipStore.findByGroupContactAndPerspective(
                groupId = groupId,
                contactId = contactId,
                perspective = GroupMembershipPerspective.OWNER.name
            )
        check(currentMemberKey != null || membership != null) { "Group member was not found" }
        check(membership?.status?.isTerminalStatus() != true) { "Group member is already inactive" }

        val signingPublicKey = currentMemberKey?.signingPublicKey?.copyOf() ?: byteArrayOf()
        val removedAt =
            maxOf(
                membership?.createdAtEpochMilliseconds ?: 0L,
                SystemClock.nowEpochMilliseconds()
            )
        return MemberRemovalDto(
            currentMemberKey = currentMemberKey,
            membership = membership,
            signingPublicKey = signingPublicKey,
            removedAt = removedAt,
            referenceId = membership?.sourceInvitationId ?: "member-$contactId"
        )
    }

    private suspend fun rotateForRemovalIfNeeded(
        groupId: String,
        contactId: String,
        reason: String,
        removal: MemberRemovalDto,
        context: GroupMembershipContext,
        signer: LocalGroupSigner
    ): Int {
        if (removal.currentMemberKey == null) {
            return GroupMemberRemovedPacket.PENDING_INVITATION_EPOCH
        }
        return rotateAfterRemoval(
            groupId = groupId,
            removedContactId = contactId,
            updatedAtEpochMilliseconds = removal.removedAt,
            membershipChange =
                GroupMembershipChangePayload(
                    reason = reason,
                    memberSigningPublicKey = removal.signingPublicKey.copyOf()
                ),
            context = context,
            signer = signer
        )
    }

    private suspend fun sendMemberRemovalPacket(
        groupId: String,
        contactId: String,
        reason: String,
        removalEpoch: Int,
        removal: MemberRemovalDto,
        signer: LocalGroupSigner
    ) {
        val packet =
            membershipPacketProtocol
                .createMemberRemoved(
                    invitationId = removal.referenceId,
                    groupId = groupId,
                    epoch = removalEpoch,
                    reason = reason,
                    challenge = removal.membership?.challenge ?: byteArrayOf(),
                    removedMemberSigningPublicKey = removal.signingPublicKey.copyOf(),
                    removedAtEpochMilliseconds = removal.removedAt,
                    ownerSigningKeyPair = signer.signingKeyPair
                ).getOrThrow()
        protocolOutbox.enqueue(contactId, packet).getOrThrow()
    }

    private suspend fun markMembershipRemoved(
        membership: GroupMembershipEntity?,
        updatedAt: Long
    ) {
        val row = membership ?: return
        membershipStore.updateStatus(
            membershipId = row.membershipId,
            expectedStatus = row.status,
            newStatus =
                GroupMembershipStateMachine.transition(
                    row.status,
                    GroupMembershipEvent.REMOVE
                ).name,
            updatedAt = updatedAt
        )
    }

    private suspend fun rotateAfterRemoval(
        groupId: String,
        removedContactId: String,
        updatedAtEpochMilliseconds: Long,
        membershipChange: GroupMembershipChangePayload?,
        context: GroupMembershipContext,
        signer: LocalGroupSigner
    ): Int {
        val currentEpoch =
            securityStore.findOwnedGroupEpoch(groupId)
                ?: error("Active group security state was not found")
        val remainingContacts =
            epochDataSource
                .loadCurrentParticipantContacts(groupId)
                .filterNot { contact -> contact.id == removedContactId }
        val localIdentity = signer.publicIdentity
        val localSigningKeyPair = signer.signingKeyPair
        val localPhoneNumber = localPhoneNumberSource.getLocalPhoneNumber().getOrThrow()
        val nextEpoch = currentEpoch + 1
        groupEpochSecurity
            .rotateOwnedGroup(
                groupId = groupId,
                title = context.title,
                createdAtEpochMilliseconds = context.createdAtEpochMilliseconds,
                updatedAtEpochMilliseconds = updatedAtEpochMilliseconds,
                memberPayloads =
                    epochDataSource.createMemberPayloads(
                        groupId = groupId,
                        localIdentity = localIdentity,
                        localPhoneNumber = localPhoneNumber,
                        contacts = remainingContacts
                    ),
                memberKeys = epochDataSource.createMemberKeys(groupId, nextEpoch, remainingContacts),
                recipients = epochDataSource.createRecipients(groupId, remainingContacts),
                localSigningKeyPair = localSigningKeyPair,
                membershipChange = membershipChange
            ).getOrThrow()

        return nextEpoch
    }

    private fun String.isTerminalStatus(): Boolean =
        this == GroupMembershipStatus.REMOVED.name ||
            this == GroupMembershipStatus.GROUP_DELETED.name ||
            this == GroupMembershipStatus.FAILED.name

    private suspend fun requireCurrentMemberKey(
        groupId: String,
        contactId: String
    ): GroupMemberKeyEntity =
        currentMemberKey(groupId, contactId)
            ?: error("Group member is not part of the current group epoch")

    private suspend fun currentMemberKey(
        groupId: String,
        contactId: String
    ): GroupMemberKeyEntity? =
        securityStore.findCurrentRemoteMemberKey(groupId, contactId)

    private class MemberRemovalDto(
        val currentMemberKey: GroupMemberKeyEntity?,
        val membership: GroupMembershipEntity?,
        val signingPublicKey: ByteArray,
        val removedAt: Long,
        val referenceId: String
    )
}
