package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupIncomingConversationRepository
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome

class RecordGroupConversationWelcomeRestartUseCase(
    private val repository: GroupIncomingConversationRepository
) {
    suspend operator fun invoke(
        welcome: GroupWelcome,
        invitationId: String?,
        isFirstWelcome: Boolean,
        persistedAt: Long
    ): Result<Unit> =
        repository.recordWelcomeRestart(
            welcome = welcome,
            invitationId = invitationId,
            isFirstWelcome = isFirstWelcome,
            persistedAt = persistedAt
        )
}
