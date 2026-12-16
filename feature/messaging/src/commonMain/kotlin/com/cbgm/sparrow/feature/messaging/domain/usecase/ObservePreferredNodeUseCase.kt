package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.repository.TransportPreferencesRepository
import kotlinx.coroutines.flow.Flow

/** The favourite gateway's node ID, or null for automatic selection. */
class ObservePreferredNodeUseCase(
    private val preferences: TransportPreferencesRepository
) {
    operator fun invoke(): Flow<String?> = preferences.observePreferredNode()
}
