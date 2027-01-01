package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.database.entity.GroupMemberKeyEntity
import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipEventDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPerspectiveDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipStatusMapper
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemovalReason
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemovalResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase
import com.cbgm.sparrow.protocol.codec.invoke
import com.cbgm.sparrow.protocol.packet.GroupLeaveRequestPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberRemovedPacket
import com.cbgm.sparrow.protocol.packet.GroupMembershipChangePayload

@Suppress("LongParameterList")
internal class GroupMemberRemovalDataSource(
    private val membershipStore: GroupMembershipStoreDataSource,
    private val enqueueProtocolPacket: EnqueueProtocolPacketUseCase,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource,
    private val groupEpochSecurity: GroupEpochSecurityDataSource,
    private val securityStore: GroupSecurityStoreDataSource,
    private val groupMembershipLock: GroupMembershipLock,
    private val epochDataSource: GroupEpochDataSource
) {
    suspend fun removeMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberRemovalResult> =
        removeWithReason(
            groupId = groupId,
            contactId = contactId,
            reason = GroupMemberRemovedPacket.REASON_REMOVED_BY_OWNER,
            context = context,
            localIdentity = localIdentity
        )

    suspend fun receiveLeaveRequest(
        memberContactId: String,
        packet: GroupLeaveRequestPacket,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberRemovalResult> =
        safeSuspendCall(logFailure = false) {
            groupMembershipLock.withLock {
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
                groupMembershipPacketDataSource
                    .verifyLeaveRequest(
                        packet = packet,
                        expectedMemberSigningPublicKey = memberKey.signingPublicKey
                    ).getOrThrow()

                removeMemberLocked(
                    groupId = packet.groupId,
                    contactId = memberContactId,
                    reason = GroupMemberRemovedPacket.REASON_MEMBER_LEFT,
                    context = context,
                    localIdentity = localIdentity
                )
            }
        }

    private suspend fun removeWithReason(
        groupId: String,
        contactId: String,
        reason: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberRemovalResult> =
        safeSuspendCall(logFailure = false) {
            require(groupId.isNotBlank()) { "Group ID must not be blank" }
            require(contactId.isNotBlank()) { "Contact ID must not be blank" }
            groupMembershipLock.withLock {
                removeMemberLocked(groupId, contactId, reason, context, localIdentity = localIdentity)
            }
        }

    private suspend fun removeMemberLocked(
        groupId: String,
        contactId: String,
        reason: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): GroupMemberRemovalResult {
        val removal = loadMemberRemoval(groupId, contactId)
        val removalEpoch = rotateForRemovalIfNeeded(groupId, contactId, reason, removal, context, localIdentity = localIdentity)
        sendMemberRemovalPacket(groupId, contactId, reason, removalEpoch, removal, localIdentity = localIdentity)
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
                perspective = GroupMembershipPerspectiveDto.OWNER.name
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
        localIdentity: LocalGroupIdentity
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
            localIdentity = localIdentity
        )
    }

    private suspend fun sendMemberRemovalPacket(
        groupId: String,
        contactId: String,
        reason: String,
        removalEpoch: Int,
        removal: MemberRemovalDto,
        localIdentity: LocalGroupIdentity
    ) {
        val packet =
            groupMembershipPacketDataSource
                .createMemberRemoved(
                    invitationId = removal.referenceId,
                    groupId = groupId,
                    epoch = removalEpoch,
                    reason = reason,
                    challenge = removal.membership?.challenge ?: byteArrayOf(),
                    removedMemberSigningPublicKey = removal.signingPublicKey.copyOf(),
                    removedAtEpochMilliseconds = removal.removedAt,
                    ownerSigningKeyPair = localIdentity.signingKeyPair
                ).getOrThrow()
        enqueueProtocolPacket(contactId, packet).getOrThrow()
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
                GroupMembershipStatusMapper.transition(
                    row.status,
                    GroupMembershipEventDto.REMOVE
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
        localIdentity: LocalGroupIdentity
    ): Int {
        val currentEpoch =
            securityStore.findOwnedGroupEpoch(groupId)
                ?: error("Active group security state was not found")
        val remainingContacts =
            epochDataSource
                .loadCurrentParticipantContacts(groupId)
                .filterNot { contact -> contact.id == removedContactId }
        val localPublicIdentity = localIdentity.publicIdentity
        val localSigningKeyPair = localIdentity.signingKeyPair
        val localPhoneNumber = localIdentity.phoneNumber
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
                        localIdentity = localPublicIdentity,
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
        this == GroupMembershipStatusDto.REMOVED.name ||
            this == GroupMembershipStatusDto.GROUP_DELETED.name ||
            this == GroupMembershipStatusDto.FAILED.name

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
