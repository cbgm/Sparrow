package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.EncryptedGroupMessage
import com.cbgm.sparrow.feature.membership.domain.repository.GroupSecurityRepository

class DecryptGroupMessageUseCase(
    private val repository: GroupSecurityRepository
) {
    suspend operator fun invoke(message: EncryptedGroupMessage, senderContactId: String): Result<String> =
        repository.decryptMessage(message = message, senderContactId = senderContactId)
}
