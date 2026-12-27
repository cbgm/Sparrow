package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityProfileRepository

/** Every contact was sent [phoneNumber]; a number changed again meanwhile stays to be told. */
class MarkPhoneNumberAnnouncedUseCase(
    private val repository: LocalIdentityProfileRepository
) {
    suspend operator fun invoke(phoneNumber: String): Result<Unit> = repository.markPhoneNumberAnnounced(phoneNumber)
}
