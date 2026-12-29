package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.repository.ContactMergeRepository

/**
 * Shows a contact created for an unknown sender by the phone number its direct messages carry. The number is only
 * stored when it derives to the routing ID the messages came from, so a sender can't claim someone else's number.
 */
class StoreSenderPhoneNumberUseCase(
    private val repository: ContactMergeRepository
) {
    suspend operator fun invoke(
        contactId: String,
        phoneNumber: String,
        updatedAtEpochMilliseconds: Long
    ): Result<Unit> = repository.storeSenderPhoneNumber(contactId, phoneNumber, updatedAtEpochMilliseconds)
}
