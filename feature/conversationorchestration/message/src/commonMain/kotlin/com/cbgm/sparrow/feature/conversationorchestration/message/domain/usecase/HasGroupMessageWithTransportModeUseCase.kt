package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.GroupMessageRepository

class HasGroupMessageWithTransportModeUseCase(
    private val repository: GroupMessageRepository
) {
    suspend operator fun invoke(groupId: String, transportMode: String): Result<Boolean> =
        repository.hasMessageWithTransportMode(groupId = groupId, transportMode = transportMode)
}
