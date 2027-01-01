package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.membership.data.dto.GROUP_ADMIN_ROLE
import com.cbgm.sparrow.feature.membership.data.dto.GroupLocalMembershipEndDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipEventDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipParticipantDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPeerDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPerspectiveDto
import com.cbgm.sparrow.feature.membership.data.dto.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipStatusMapper
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase
import com.cbgm.sparrow.protocol.codec.invoke
import com.cbgm.sparrow.protocol.packet.GroupMemberRemovedPacket
import com.cbgm.sparrow.protocol.packet.GroupMembershipChangePayload

@Suppress("LongParameterList")
internal class GroupLeaveDataSource(
    private val membershipStore: GroupMembershipStoreDataSource,
    private val enqueueProtocolPacket: EnqueueProtocolPacketUseCase,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource,
    private val groupEpochSecurity: GroupEpochSecurityDataSource,
    private val securityStore: GroupSecurityStoreDataSource,
    private val groupMembershipLock: GroupMembershipLock,
    private val epochDataSource: GroupEpochDataSource,
    private val groupKeyLocalDataSource: GroupKeyLocalDataSource
) {
    suspend fun transferAdminAndLeave(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupLocalMembershipEndDto> =
        safeSuspendCall(logFailure = false) {
            require(groupId.isNotBlank()) { "Group ID must not be blank" }
            require(contactId.isNotBlank()) { "Contact ID must not be blank" }
            groupMembershipLock.withLock {
                check(securityStore.findLocalRole(groupId)?.isGroupAdminRole() == true) {
                    "Only a group admin can transfer administration before leaving"
                }
                leaveAsAdmin(groupId, promoteContactId = contactId, context = context, localIdentity = localIdentity)
            }
        }

    suspend fun leaveGroup(
        groupId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupLocalMembershipEndDto> =
        safeSuspendCall(logFailure = false) {
            require(groupId.isNotBlank()) { "Group ID must not be blank" }
            groupMembershipLock.withLock {
                val localRole = securityStore.findLocalRole(groupId)
                if (localRole?.isGroupAdminRole() == true) {
                    leaveAsAdmin(groupId, promoteContactId = null, context = context, localIdentity = localIdentity)
                } else {
                    leaveAsMember(groupId, localIdentity = localIdentity)
                }
            }
        }

    private suspend fun leaveAsAdmin(
        groupId: String,
        promoteContactId: String?,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): GroupLocalMembershipEndDto {
        val participants = epochDataSource.findCurrentParticipants(groupId)
        if (participants.isEmpty()) {
            check(promoteContactId == null) { "There is no group member to promote" }
            val epoch = securityStore.findCurrentEpoch(groupId) ?: 1
            return endLocalMembership(
                groupId = groupId,
                referenceId = "local-admin-leave-$groupId",
                epoch = epoch,
                endedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds()
            )
        }

        val promotedParticipant = resolvePromotedParticipant(groupId, participants, promoteContactId)
        if (promotedParticipant == null) {
            requireAnotherValidAdmin(groupId, participants)
        }
        return rotateGroupBeforeAdminLeaves(groupId, promotedParticipant, context, localIdentity = localIdentity)
    }

    private suspend fun resolvePromotedParticipant(
        groupId: String,
        participants: List<GroupMembershipParticipantDto>,
        contactId: String?
    ): GroupMembershipParticipantDto? {
        val participant =
            contactId?.let { targetId ->
                participants.firstOrNull { row -> row.contactId == targetId }
                    ?: error("Only an active group member can be promoted before leaving")
            } ?: return null
        requireCurrentMemberKey(groupId, participant.contactId)
        return participant
    }

    private suspend fun requireAnotherValidAdmin(
        groupId: String,
        participants: List<GroupMembershipParticipantDto>
    ) {
        val validAdminExists =
            participants.any { participant ->
                val memberKey = currentMemberKey(groupId, participant.contactId) ?: return@any false
                memberKey.role.isGroupAdminRole()
            }
        check(validAdminExists) { "Promote another group admin before leaving" }
    }

    private suspend fun rotateGroupBeforeAdminLeaves(
        groupId: String,
        promotedParticipant: GroupMembershipParticipantDto?,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): GroupLocalMembershipEndDto {
        val currentEpoch =
            securityStore.findOwnedGroupEpoch(groupId)
                ?: error("Active group security state was not found")
        val contacts =
            epochDataSource
                .loadCurrentParticipantContacts(groupId)
                .sortedBy(GroupMembershipPeerDto::id)
        val localPublicIdentity = localIdentity.publicIdentity
        val localSigningKeyPair = localIdentity.signingKeyPair
        val localPhoneNumber = localIdentity.phoneNumber
        val now = maxOf(context.createdAtEpochMilliseconds, SystemClock.nowEpochMilliseconds())
        val roleOverrides =
            promotedParticipant
                ?.let { participant -> mapOf(participant.contactId to GROUP_ADMIN_ROLE) }
                .orEmpty()

        groupEpochSecurity
            .rotateOwnedGroup(
                groupId = groupId,
                title = context.title,
                createdAtEpochMilliseconds = context.createdAtEpochMilliseconds,
                updatedAtEpochMilliseconds = now,
                memberPayloads =
                    epochDataSource.createMemberPayloads(
                        groupId = groupId,
                        localIdentity = localPublicIdentity,
                        localPhoneNumber = localPhoneNumber,
                        contacts = contacts,
                        roleOverrides = roleOverrides
                    ).filterNot { member ->
                        member.signingPublicKey.contentEquals(localSigningKeyPair.publicKey)
                    },
                memberKeys = epochDataSource.createMemberKeys(groupId, currentEpoch + 1, contacts, roleOverrides),
                recipients = epochDataSource.createRecipients(groupId, contacts),
                localSigningKeyPair = localSigningKeyPair,
                membershipChange =
                    GroupMembershipChangePayload(
                        reason = GroupMemberRemovedPacket.REASON_MEMBER_LEFT,
                        memberSigningPublicKey = localSigningKeyPair.publicKey.copyOf()
                    )
            ).getOrThrow()
        return endLocalMembership(
            groupId = groupId,
            referenceId = "local-admin-leave-$groupId",
            epoch = currentEpoch + 1,
            endedAtEpochMilliseconds = now
        )
    }

    private suspend fun leaveAsMember(groupId: String, localIdentity: LocalGroupIdentity): GroupLocalMembershipEndDto {
        val participants = epochDataSource.findCurrentParticipants(groupId)
        val adminParticipant =
            participants
                .filter { participant -> participant.role.isGroupAdminRole() }
                .minByOrNull(GroupMembershipParticipantDto::contactId)
        if (adminParticipant == null) {
            val epoch = securityStore.findCurrentEpoch(groupId) ?: 1
            return endLocalMembership(
                groupId = groupId,
                referenceId = "local-member-leave-$groupId",
                epoch = epoch,
                endedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds()
            )
        }

        val membership =
            membershipStore.findByGroupId(groupId)
                .firstOrNull { row -> row.perspective == GroupMembershipPerspectiveDto.MEMBER.name }
        val epoch =
            securityStore.findCurrentEpoch(groupId)
                ?: error("Active group security state was not found")
        val now = SystemClock.nowEpochMilliseconds()
        val localSigningKeyPair = localIdentity.signingKeyPair
        val leaveRequest =
            groupMembershipPacketDataSource
                .createLeaveRequest(
                    invitationId = membership?.sourceInvitationId ?: "member-${localSigningKeyPair.publicKey.contentHashCode()}",
                    groupId = groupId,
                    epoch = epoch,
                    challenge = membership?.challenge ?: byteArrayOf(),
                    requestedAtEpochMilliseconds = now,
                    memberSigningKeyPair = localSigningKeyPair
                ).getOrThrow()
        enqueueProtocolPacket(adminParticipant.contactId, leaveRequest).getOrThrow()
        membership?.let { row ->
            membershipStore.updateStatus(
                membershipId = row.membershipId,
                expectedStatus = row.status,
                newStatus =
                    GroupMembershipStatusMapper.transition(
                        row.status,
                        GroupMembershipEventDto.LEAVE_REQUESTED
                    ).name,
                updatedAt = now
            )
        }
        return endLocalMembership(
            groupId = groupId,
            referenceId = membership?.sourceInvitationId ?: "local-member-leave-$groupId",
            epoch = epoch,
            endedAtEpochMilliseconds = now
        )
    }

    private suspend fun endLocalMembership(
        groupId: String,
        referenceId: String,
        epoch: Int,
        endedAtEpochMilliseconds: Long
    ): GroupLocalMembershipEndDto {
        securityStore.retireLocalMembership(groupId, endedAtEpochMilliseconds)
        // A group the user left keeps no key on the device.
        groupKeyLocalDataSource.deleteGroup(groupId)
        membershipStore.deleteByGroupId(groupId)
        return GroupLocalMembershipEndDto(
            groupId = groupId,
            referenceId = referenceId,
            epoch = epoch,
            endedAtEpochMilliseconds = endedAtEpochMilliseconds
        )
    }

    private suspend fun requireCurrentMemberKey(
        groupId: String,
        contactId: String
    ) =
        currentMemberKey(groupId, contactId)
            ?: error("Group member is not part of the current group epoch")

    private suspend fun currentMemberKey(
        groupId: String,
        contactId: String
    ) =
        securityStore.findCurrentRemoteMemberKey(groupId, contactId)
}
