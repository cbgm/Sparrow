package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemovalResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository
import com.cbgm.sparrow.protocol.packet.GroupLeaveRequestPacket

class ReceiveGroupLeaveRequestUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        memberContactId: String,
        packet: GroupLeaveRequestPacket,
        context: GroupMembershipContext
    ): Result<GroupMemberRemovalResult> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.receiveLeaveRequest(memberContactId, packet, context, localIdentity = localIdentity).getOrThrow()
        }
}
