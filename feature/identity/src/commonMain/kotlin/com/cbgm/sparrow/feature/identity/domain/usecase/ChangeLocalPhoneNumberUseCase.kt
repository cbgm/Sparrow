package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityProfileRepository

/** Replaces the device's number with [phoneNumber], which was just verified by SMS. Contacts are told afterwards. */
class ChangeLocalPhoneNumberUseCase(
    private val repository: LocalIdentityProfileRepository
) {
    suspend operator fun invoke(phoneNumber: String): Result<Unit> = repository.changePhoneNumber(phoneNumber)
}
