package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityProfileRepository
import kotlinx.coroutines.flow.Flow

class ObserveLocalPhoneNumberUseCase(
    private val repository: LocalIdentityProfileRepository
) {
    operator fun invoke(): Flow<String?> = repository.observePhoneNumber()
}
