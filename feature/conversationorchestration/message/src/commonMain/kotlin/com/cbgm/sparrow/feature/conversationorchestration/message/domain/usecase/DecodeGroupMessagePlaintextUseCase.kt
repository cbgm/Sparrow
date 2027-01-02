package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.GroupMessagePlaintext
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.GroupMessagePlaintextRepository

class DecodeGroupMessagePlaintextUseCase(
    private val groupMessagePlaintextRepository: GroupMessagePlaintextRepository
) {
    operator fun invoke(plaintext: String): GroupMessagePlaintext = groupMessagePlaintextRepository.decode(plaintext)
}
