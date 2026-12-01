package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.model.PhoneNumberBindingStatus
import com.cbgm.sparrow.feature.identity.domain.repository.PhoneNumberBindingRepository
import kotlinx.coroutines.flow.Flow

/** Whether the phone number has to be verified again on the current network. */
class ObservePhoneNumberBindingUseCase(
    private val repository: PhoneNumberBindingRepository
) {
    operator fun invoke(): Flow<PhoneNumberBindingStatus> = repository.observe()
}
