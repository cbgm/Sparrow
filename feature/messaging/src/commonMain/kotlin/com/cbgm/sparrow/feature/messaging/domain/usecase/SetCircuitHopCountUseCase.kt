package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.domain.repository.TransportPreferencesRepository

/** Saves the chosen hop count; the running circuit is rebuilt with it. */
class SetCircuitHopCountUseCase(
    private val preferences: TransportPreferencesRepository
) {
    suspend operator fun invoke(hopCount: Int): Result<Unit> = safeSuspendCall { preferences.setHopCount(hopCount) }
}
