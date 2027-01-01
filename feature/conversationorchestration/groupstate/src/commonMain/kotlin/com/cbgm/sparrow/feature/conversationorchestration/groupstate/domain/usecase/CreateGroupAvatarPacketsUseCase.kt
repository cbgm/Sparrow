package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatarState
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupAdminContext
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupAvatarPacketRepository
import com.cbgm.sparrow.protocol.packet.GroupAvatarUpdatedPacket

/** Signs one group avatar packet per recipient. */
class CreateGroupAvatarPacketsUseCase(
    private val groupAvatarPacketRepository: GroupAvatarPacketRepository
) {
    suspend operator fun invoke(
        state: GroupAvatarState,
        context: GroupAdminContext,
        recipients: Set<String> = context.recipientContactIds
    ): Result<Map<String, GroupAvatarUpdatedPacket>> =
        safeSuspendCall(logFailure = false) {
            recipients.associateWith { groupAvatarPacketRepository.create(state, context).getOrThrow() }
        }
}
