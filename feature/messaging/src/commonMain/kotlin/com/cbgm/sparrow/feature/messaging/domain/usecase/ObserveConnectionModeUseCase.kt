package com.cbgm.sparrow.feature.messaging.domain.usecase

import com.cbgm.sparrow.feature.messaging.domain.model.ConnectionMode
import com.cbgm.sparrow.feature.messaging.domain.repository.TransportPreferencesRepository
import com.cbgm.sparrow.feature.messaging.domain.rule.keepsConnectionWhileClosed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** How messages reach the device while Sparrow is closed; where that is impossible (iOS), only while it is open. */
class ObserveConnectionModeUseCase(
    private val preferences: TransportPreferencesRepository
) {
    operator fun invoke(): Flow<ConnectionMode> =
        preferences.observeConnectionMode().map { mode -> mode.takeIf { keepsConnectionWhileClosed() } ?: ConnectionMode.WHILE_OPEN }
}
