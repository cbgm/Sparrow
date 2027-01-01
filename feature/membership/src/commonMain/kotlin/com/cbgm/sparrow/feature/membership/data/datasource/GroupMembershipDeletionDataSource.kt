package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.dto.GROUP_LEFT_ROLE
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPerspectiveDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.data.engine.GroupPacketBroadcaster
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase
import com.cbgm.sparrow.protocol.codec.invoke
import com.cbgm.sparrow.protocol.packet.GroupConversationDeletedPacket

@Suppress("LongParameterList")
internal class GroupMembershipDeletionDataSource(
    private val membershipStore: GroupMembershipStoreDataSource,
    private val securityStore: GroupSecurityStoreDataSource,
    private val enqueueProtocolPacket: EnqueueProtocolPacketUseCase,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource,
    private val groupPacketBroadcaster: GroupPacketBroadcaster,
    private val administration: GroupMembershipAdministrationDataSource,
    private val groupMembershipLock: GroupMembershipLock,
    private val groupKeyLocalDataSource: GroupKeyLocalDataSource
) {
    suspend fun deleteGroupConversation(
        groupId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<Long> =
        safeSuspendCall(logFailure = false) {
            require(groupId.isNotBlank()) { "Group ID must not be blank" }
            val localRole = securityStore.findLocalRole(groupId)
            if (localRole != null) {
                if (localRole != GROUP_LEFT_ROLE) {
                    administration.leaveGroup(groupId, context, localIdentity = localIdentity).getOrThrow()
                }
                membershipStore.deleteByGroupId(groupId)
                return@safeSuspendCall SystemClock.nowEpochMilliseconds()
            }

            val memberships = membershipStore.findByGroupId(groupId)
            val hasOwnerMembership =
                memberships.any { membership ->
                    membership.perspective == GroupMembershipPerspectiveDto.OWNER.name
                }
            if (hasOwnerMembership) {
                deleteOwnedGroupConversation(groupId, memberships, localIdentity = localIdentity)
            } else {
                deleteJoinedGroupConversation(groupId, memberships, context, localIdentity = localIdentity)
            }
        }

    private suspend fun deleteOwnedGroupConversation(
        groupId: String,
        memberships: List<GroupMembershipEntity>,
        localIdentity: LocalGroupIdentity
    ): Long =
        groupMembershipLock.withLock {
            val now =
                maxOf(
                    SystemClock.nowEpochMilliseconds(),
                    memberships.maxOfOrNull(GroupMembershipEntity::createdAtEpochMilliseconds) ?: 0L
                )
            val epoch =
                securityStore.findOwnedGroupEpoch(groupId)
                    ?: GroupConversationDeletedPacket.PENDING_GROUP_EPOCH
            val signingKeyPair = localIdentity.signingKeyPair

            val packetsByContactId =
                memberships
                    .filterNot { membership -> membership.status.isTerminalStatus() }
                    .associate { membership ->
                        membership.contactId to
                            groupMembershipPacketDataSource
                                .createConversationDeleted(
                                    invitationId = membership.sourceInvitationId,
                                    groupId = groupId,
                                    epoch = epoch,
                                    challenge = membership.challenge,
                                    deletedAtEpochMilliseconds = now,
                                    ownerSigningKeyPair = signingKeyPair
                                ).getOrThrow()
                    }
            groupPacketBroadcaster.enqueueAll(packetsByContactId).getOrThrow()

            securityStore.deleteGroup(groupId)
            groupKeyLocalDataSource.deleteGroup(groupId)
            membershipStore.deleteByGroupId(groupId)
            now
        }

    private suspend fun deleteJoinedGroupConversation(
        groupId: String,
        memberships: List<GroupMembershipEntity>,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Long {
        val membership =
            memberships
                .filter { candidate ->
                    candidate.perspective == GroupMembershipPerspectiveDto.MEMBER.name &&
                        (
                            candidate.status.isIncomingStatus() ||
                                candidate.status == GroupMembershipStatusDto.ACTIVE.name
                        )
                }.maxByOrNull(GroupMembershipEntity::updatedAtEpochMilliseconds)
        if (membership != null) {
            when (membership.status) {
                GroupMembershipStatusDto.ACTIVE.name -> administration.leaveGroup(groupId, context, localIdentity = localIdentity).getOrThrow()
                GroupMembershipStatusDto.STAGED.name,
                GroupMembershipStatusDto.JOIN_REQUEST_SENT.name,
                GroupMembershipStatusDto.WAITING_FOR_ACTIVATION.name -> {
                    val decline =
                        groupMembershipPacketDataSource
                            .createDecline(
                                invitationId = membership.sourceInvitationId,
                                groupId = groupId,
                                challenge = membership.challenge,
                                memberSigningKeyPair =
                                    localIdentity.signingKeyPair
                            ).getOrThrow()
                    enqueueProtocolPacket(membership.contactId, decline).getOrThrow()
                }
            }
        }

        val deletedAt = maxOf(
            SystemClock.nowEpochMilliseconds(),
            memberships.maxOfOrNull(GroupMembershipEntity::createdAtEpochMilliseconds) ?: 0L
        )
        securityStore.deleteGroup(groupId)
        groupKeyLocalDataSource.deleteGroup(groupId)
        membershipStore.deleteByGroupId(groupId)
        return deletedAt
    }

    private fun String.isIncomingStatus(): Boolean =
        this == GroupMembershipStatusDto.STAGED.name ||
            this == GroupMembershipStatusDto.JOIN_REQUEST_SENT.name ||
            this == GroupMembershipStatusDto.WAITING_FOR_ACTIVATION.name

    private fun String.isTerminalStatus(): Boolean =
        this == GroupMembershipStatusDto.REMOVED.name ||
            this == GroupMembershipStatusDto.GROUP_DELETED.name ||
            this == GroupMembershipStatusDto.FAILED.name
}
