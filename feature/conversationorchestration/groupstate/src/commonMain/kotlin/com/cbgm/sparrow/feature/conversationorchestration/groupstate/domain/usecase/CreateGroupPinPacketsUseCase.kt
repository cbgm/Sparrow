package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupAdminContext
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupPinState
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupPinPacketRepository
import com.cbgm.sparrow.protocol.packet.GroupPinUpdatedPacket

/** Signs one pin packet per recipient; a pinned poll carries its current votes ([SharePinnedPollVotersUseCase]). */
class CreateGroupPinPacketsUseCase(
    private val groupPinPacketRepository: GroupPinPacketRepository,
    private val sharePinnedPollVoters: SharePinnedPollVotersUseCase,
    private val loadPinnableMessageParts: LoadPinnableMessagePartsUseCase
) {
    suspend operator fun invoke(
        pin: GroupPinState,
        context: GroupAdminContext,
        recipients: Set<String> = context.recipientContactIds
    ): Result<Map<String, GroupPinUpdatedPacket>> =
        safeSuspendCall(logFailure = false) {
            val shared = sharePinnedPollVoters(pin).getOrThrow()
            val storedParts = shared.messageId?.let { messageId -> loadPinnableMessageParts(messageId).getOrThrow() }.orEmpty()
            recipients.associateWith { groupPinPacketRepository.create(shared, context, storedParts).getOrThrow() }
        }
}
