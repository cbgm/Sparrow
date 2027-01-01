package com.cbgm.sparrow.feature.messaging.data.repository

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.messaging.data.datasource.NodeEndpointRemoteDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.RoutingIdLocalDataSource
import com.cbgm.sparrow.feature.messaging.data.datasource.TransportDiagnosticsDataSource
import com.cbgm.sparrow.feature.messaging.domain.model.TransportDiagnostics
import com.cbgm.sparrow.feature.messaging.domain.repository.TransportDiagnosticsRepository
import com.cbgm.sparrow.feature.messaging.domain.rule.isRecoverableConnectivityFailure
import com.cbgm.sparrow.feature.messaging.domain.rule.isUnavailableNodeDirectory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow

/** The diagnostics of the home node connection for the developer menu, refreshed on request. */
internal class TransportDiagnosticsRepositoryImpl(
    private val routingIdDataSource: RoutingIdLocalDataSource,
    private val nodeEndpointDataSource: NodeEndpointRemoteDataSource,
    private val diagnosticsDataSource: TransportDiagnosticsDataSource
) : TransportDiagnosticsRepository {
    private val logger = SparrowLog.withTag("TransportDiagnosticsRepositoryImpl")

    override val diagnostics: StateFlow<TransportDiagnostics> = diagnosticsDataSource.diagnostics

    override suspend fun refreshDiagnostics() {
        routingIdDataSource.getLocalRoutingId()
            .onFailure { failure -> logger.error(failure) { "Could not obtain local routing ID for diagnostics" } }
            .getOrNull()?.let { routingId ->
                nodeEndpointDataSource
                    .resolve(
                        localRoutingId = routingId,
                        forceRefresh = true
                    ).fold(
                        onSuccess = diagnosticsDataSource::resolved,
                        onFailure = { error ->
                            if (error is CancellationException) throw error
                            if (error.isRecoverableConnectivityFailure() || error.isUnavailableNodeDirectory()) {
                                logger.debug { "Transport diagnostics unavailable while offline: ${error.message}" }
                            } else {
                                logger.error(error) { "Live transport diagnostics refresh failed" }
                            }
                        }
                    )
            }
    }
}
