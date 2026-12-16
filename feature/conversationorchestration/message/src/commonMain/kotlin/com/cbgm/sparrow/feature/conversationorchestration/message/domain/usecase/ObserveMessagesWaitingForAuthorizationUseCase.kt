package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.StoredMessage
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.DirectMessageRepository
import kotlinx.coroutines.flow.Flow

/** Direct messages that wait for the contact to authorize this device. */
class ObserveMessagesWaitingForAuthorizationUseCase(
    private val repository: DirectMessageRepository
) {
    operator fun invoke(): Flow<List<StoredMessage>> = repository.observeWaitingForAuthorization()
}
