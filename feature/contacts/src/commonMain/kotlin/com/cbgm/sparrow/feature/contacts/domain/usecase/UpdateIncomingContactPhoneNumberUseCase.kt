package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.repository.ContactMergeRepository

/**
 * Shows a peer without a name by the phone number its invitation claims. The number is stored as the peer's own
 * only when its keys already belong to a known contact: a phone book import would otherwise link a stranger who
 * merely claimed the number.
 */
class UpdateIncomingContactPhoneNumberUseCase(
    private val repository: ContactMergeRepository
) {
    suspend operator fun invoke(
        peerId: String,
        phoneNumber: String,
        knownByKeys: Boolean,
        updatedAtEpochMilliseconds: Long
    ): Result<Unit> =
        repository.updateIncomingMetadata(
            peerId = peerId,
            phoneNumber = phoneNumber,
            storePhoneNumber = knownByKeys,
            updatedAtEpochMilliseconds = updatedAtEpochMilliseconds
        )
}
