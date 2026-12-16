package com.cbgm.sparrow.feature.messaging.domain.repository

import com.cbgm.sparrow.feature.messaging.domain.model.TransportDiagnostics
import kotlinx.coroutines.flow.StateFlow

interface TransportDiagnosticsRepository {
    val diagnostics: StateFlow<TransportDiagnostics>

    suspend fun refreshDiagnostics()
}
