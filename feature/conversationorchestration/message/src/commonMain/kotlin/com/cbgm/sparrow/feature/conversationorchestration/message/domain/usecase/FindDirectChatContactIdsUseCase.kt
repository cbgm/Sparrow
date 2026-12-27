package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.PhoneNumberChangeRepository

class FindDirectChatContactIdsUseCase(
    private val repository: PhoneNumberChangeRepository
) {
    suspend operator fun invoke(): Result<List<String>> = repository.findDirectChatContactIds()
}
