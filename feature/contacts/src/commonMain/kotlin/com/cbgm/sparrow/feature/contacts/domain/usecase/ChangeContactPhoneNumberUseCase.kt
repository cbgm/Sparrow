package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.repository.ContactMergeRepository

/** Stores the new number a peer with a direct chat told; its keys already identify it. */
class ChangeContactPhoneNumberUseCase(
    private val repository: ContactMergeRepository
) {
    suspend operator fun invoke(
        peerId: String,
        phoneNumber: String,
        updatedAtEpochMilliseconds: Long
    ): Result<Unit> =
        repository.changePhoneNumber(
            peerId = peerId,
            phoneNumber = phoneNumber,
            updatedAtEpochMilliseconds = updatedAtEpochMilliseconds
        )
}
