package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.PhoneNumberChangeRepository

/** Shows in the direct chat that the contact changed its number; a redelivered change keeps its single line. */
class RecordContactPhoneNumberChangeUseCase(
    private val repository: PhoneNumberChangeRepository
) {
    suspend operator fun invoke(
        conversationId: String,
        contactId: String,
        eventId: String,
        phoneNumber: String,
        atEpochMilliseconds: Long
    ): Result<Unit> =
        repository.recordContactChange(
            conversationId = conversationId,
            contactId = contactId,
            eventId = eventId,
            phoneNumber = phoneNumber,
            atEpochMilliseconds = atEpochMilliseconds
        )
}
