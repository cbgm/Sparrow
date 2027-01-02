package com.cbgm.sparrow.feature.membership.data.datasource
import com.cbgm.sparrow.feature.membership.data.dto.GroupLocalMembershipEndDto
import com.cbgm.sparrow.feature.membership.domain.model.GroupLeaveRequest
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPromotionResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemovalResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity

internal class GroupMembershipAdministrationDataSource(
    private val promotionDataSource: GroupMemberPromotionDataSource,
    private val removalDataSource: GroupMemberRemovalDataSource,
    private val leaveDataSource: GroupLeaveDataSource
) {
    suspend fun removeMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberRemovalResult> = removalDataSource.removeMember(groupId, contactId, context, localIdentity = localIdentity)

    suspend fun promoteMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberPromotionResult> = promotionDataSource.promoteMember(groupId, contactId, context, localIdentity = localIdentity)

    suspend fun rotateAfterAdminLeft(
        groupId: String,
        expectedEpoch: Int,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> = promotionDataSource.rotateAfterAdminLeft(groupId, expectedEpoch, context, localIdentity = localIdentity)

    suspend fun transferAdminAndLeave(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupLocalMembershipEndDto> = leaveDataSource.transferAdminAndLeave(groupId, contactId, context, localIdentity = localIdentity)

    suspend fun leaveGroup(
        groupId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupLocalMembershipEndDto> = leaveDataSource.leaveGroup(groupId, context, localIdentity = localIdentity)

    suspend fun receiveLeaveRequest(
        memberContactId: String,
        leaveRequest: GroupLeaveRequest,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberRemovalResult> =
        removalDataSource.receiveLeaveRequest(memberContactId, leaveRequest, context, localIdentity = localIdentity)
}
