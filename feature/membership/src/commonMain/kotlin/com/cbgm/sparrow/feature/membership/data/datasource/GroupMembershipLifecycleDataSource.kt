package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.feature.membership.data.model.GroupLocalMembershipEndDto
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPromotionResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemovalResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.protocol.packet.GroupLeaveRequestPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivationAcknowledgementPacket
import com.cbgm.sparrow.protocol.packet.GroupReadyAcknowledgementPacket

/**
 * Transitional facade for established group-membership lifecycle operations.
 *
 * Each branch is resolved only when that operation is actually used. This prevents the packet
 * routing graph from eagerly constructing unrelated administration/deletion dependencies while
 * those remaining cross-feature seams are being removed.
 */
class GroupMembershipLifecycleDataSource internal constructor(
    private val activationSource: () -> GroupMembershipActivationDataSource,
    private val administrationSource: () -> GroupMembershipAdministrationDataSource,
    private val deletionSource: () -> GroupMembershipDeletionDataSource
) {
    private val activation: GroupMembershipActivationDataSource
        get() = activationSource()

    private val administration: GroupMembershipAdministrationDataSource
        get() = administrationSource()

    private val deletion: GroupMembershipDeletionDataSource
        get() = deletionSource()

    suspend fun removeMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberRemovalResult> = administration.removeMember(groupId, contactId, context, localIdentity = localIdentity)

    suspend fun promoteMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberPromotionResult> = administration.promoteMember(groupId, contactId, context, localIdentity = localIdentity)

    suspend fun rotateAfterAdminLeft(
        groupId: String,
        expectedEpoch: Int,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> = administration.rotateAfterAdminLeft(groupId, expectedEpoch, context, localIdentity = localIdentity)

    internal suspend fun transferAdminAndLeave(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupLocalMembershipEndDto> = administration.transferAdminAndLeave(groupId, contactId, context, localIdentity = localIdentity)

    internal suspend fun leaveGroup(
        groupId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupLocalMembershipEndDto> = administration.leaveGroup(groupId, context, localIdentity = localIdentity)

    suspend fun deleteGroupConversation(
        groupId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<Long> = deletion.deleteGroupConversation(groupId, context, localIdentity = localIdentity)

    suspend fun receiveLeaveRequest(
        memberContactId: String,
        packet: GroupLeaveRequestPacket,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberRemovalResult> = administration.receiveLeaveRequest(memberContactId, packet, context, localIdentity = localIdentity)

    suspend fun receiveReadyAcknowledgement(
        memberContactId: String,
        packet: GroupReadyAcknowledgementPacket,
        receivedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> =
        activation.receiveReadyAcknowledgement(
            memberContactId = memberContactId,
            packet = packet,
            receivedAtEpochMilliseconds = receivedAtEpochMilliseconds,
            localIdentity = localIdentity
        )

    suspend fun receiveMemberActivationAcknowledgement(
        packet: GroupMemberActivationAcknowledgementPacket,
        acknowledgingContactId: String,
        transportMode: String,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> =
        activation.receiveMemberActivationAcknowledgement(
            packet = packet,
            acknowledgingContactId = acknowledgingContactId,
            transportMode = transportMode,
            localIdentity = localIdentity
        )
}
