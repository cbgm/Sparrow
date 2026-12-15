package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.feature.membership.data.model.GroupLocalMembershipEndDto
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPromotionResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemovalResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupSigner
import com.cbgm.sparrow.protocol.packet.GroupLeaveRequestPacket

internal class GroupMembershipAdministrationDataSource(
    private val promotionDataSource: GroupMemberPromotionDataSource,
    private val removalDataSource: GroupMemberRemovalDataSource,
    private val leaveDataSource: GroupLeaveDataSource
) {
    suspend fun removeMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        signer: LocalGroupSigner
    ): Result<GroupMemberRemovalResult> = removalDataSource.removeMember(groupId, contactId, context, signer = signer)

    suspend fun promoteMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        signer: LocalGroupSigner
    ): Result<GroupMemberPromotionResult> = promotionDataSource.promoteMember(groupId, contactId, context, signer = signer)

    suspend fun rotateAfterAdminLeft(
        groupId: String,
        expectedEpoch: Int,
        context: GroupMembershipContext,
        signer: LocalGroupSigner
    ): Result<Unit> = promotionDataSource.rotateAfterAdminLeft(groupId, expectedEpoch, context, signer = signer)

    suspend fun transferAdminAndLeave(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        signer: LocalGroupSigner
    ): Result<GroupLocalMembershipEndDto> = leaveDataSource.transferAdminAndLeave(groupId, contactId, context, signer = signer)

    suspend fun leaveGroup(
        groupId: String,
        context: GroupMembershipContext,
        signer: LocalGroupSigner
    ): Result<GroupLocalMembershipEndDto> = leaveDataSource.leaveGroup(groupId, context, signer = signer)

    suspend fun receiveLeaveRequest(
        memberContactId: String,
        packet: GroupLeaveRequestPacket,
        context: GroupMembershipContext,
        signer: LocalGroupSigner
    ): Result<GroupMemberRemovalResult> =
        removalDataSource.receiveLeaveRequest(memberContactId, packet, context, signer = signer)
}
