package com.cbgm.sparrow.feature.transport.domain.usecase

import com.cbgm.sparrow.feature.transport.domain.model.ControlPlaneSources
import com.cbgm.sparrow.feature.transport.domain.repository.ControlPlaneConfigurationRepository
import com.cbgm.sparrow.feature.transport.domain.repository.ControlPlaneStatusRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class ObserveControlPlaneSourcesUseCase(
    private val configuration: ControlPlaneConfigurationRepository,
    private val statusStore: ControlPlaneStatusRepository
) {
    operator fun invoke(): Flow<ControlPlaneSources> =
        combine(
            combine(statusStore.statuses, configuration.manualBaseUrls, configuration.directoryBaseUrls, ::Triple),
            configuration.vouchedBaseUrls,
            configuration.directoryUrl,
            configuration.jsonDirectoryUrl,
            configuration.jsonDirectoryBaseUrls
        ) {
            (statuses, manualBaseUrls, directoryBaseUrls),
            vouchedBaseUrls,
            directoryUrl,
            jsonDirectoryUrl,
            jsonDirectoryBaseUrls
            ->
            ControlPlaneSources(
                statuses = statuses,
                manualBaseUrls = manualBaseUrls,
                directoryBaseUrls = directoryBaseUrls,
                vouchedBaseUrls = vouchedBaseUrls,
                directoryUrl = directoryUrl,
                jsonDirectoryUrl = jsonDirectoryUrl,
                jsonDirectoryBaseUrls = jsonDirectoryBaseUrls
            )
        }
}
