package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupIncomingConversationRepository
import com.cbgm.sparrow.protocol.packet.GroupCreatedPacket

class RecordGroupConversationWelcomeRestartUseCase(
    private val repository: GroupIncomingConversationRepository
) {
    suspend operator fun invoke(
        packet: GroupCreatedPacket,
        invitationId: String?,
        isFirstWelcome: Boolean,
        persistedAt: Long
    ): Result<Unit> =
        repository.recordWelcomeRestart(
            packet = packet,
            invitationId = invitationId,
            isFirstWelcome = isFirstWelcome,
            persistedAt = persistedAt
        )
}
