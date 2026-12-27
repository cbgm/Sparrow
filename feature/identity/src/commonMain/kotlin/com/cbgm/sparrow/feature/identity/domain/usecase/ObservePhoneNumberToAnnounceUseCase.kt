package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.model.PhoneNumberAnnouncement
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityProfileRepository
import kotlinx.coroutines.flow.Flow

/** The changed number the contacts were not told yet; null when there is none. */
class ObservePhoneNumberToAnnounceUseCase(
    private val repository: LocalIdentityProfileRepository
) {
    operator fun invoke(): Flow<PhoneNumberAnnouncement?> = repository.observePhoneNumberToAnnounce()
}
