package com.cbgm.sparrow.feature.settings.presentation.network.mapper

import com.cbgm.sparrow.feature.settings.presentation.network.model.ControlPlaneAddSource
import com.cbgm.sparrow.feature.settings.presentation.network.model.ControlPlaneDirectoryError
import com.cbgm.sparrow.feature.settings.presentation.network.model.ControlPlaneSettingsError
import com.cbgm.sparrow.feature.settings.presentation.network.model.ControlPlaneSettingsUiState
import com.cbgm.sparrow.feature.settings.presentation.network.model.ControlPlaneUi
import com.cbgm.sparrow.feature.settings.presentation.network.model.ControlPlaneUiSource
import com.cbgm.sparrow.feature.settings.presentation.network.model.ControlPlaneUiStatus
import com.cbgm.sparrow.feature.transport.domain.model.ControlPlaneEndpointStatus
import com.cbgm.sparrow.feature.transport.domain.model.ControlPlaneReachability

/**
 * A Control Plane may be independently configured by the user AND discovered
 * from a directory. Display one entry in each applicable section; a directory
 * entry never masquerades as a manual entry and manual removal stays available.
 * Omit transient node-advertised hints: they are not signed directory members
 * and they were never added manually by the user. Planes added by vouches of
 * trusted Control Planes are shown as such.
 */
internal fun List<ControlPlaneEndpointStatus>.toControlPlaneUiModels(
    manual: Set<String>,
    directory: Set<String>,
    vouched: Set<String>,
    jsonList: Set<String>
): List<ControlPlaneUi> {
    val statusByUrl = associateBy { it.endpoint.baseUrl }

    fun entry(url: String, source: ControlPlaneUiSource): ControlPlaneUi =
        ControlPlaneUi(
            url = url,
            status = statusByUrl[url]?.toControlPlaneUiStatus() ?: ControlPlaneUiStatus.CHECKING,
            source = source,
            canRemove = source == ControlPlaneUiSource.MANUAL
        )
    val discovered = (directory - vouched).map { entry(it, ControlPlaneUiSource.DIRECTORY) } +
        (vouched intersect directory).map { entry(it, ControlPlaneUiSource.VOUCHED) } +
        (jsonList - directory).map { entry(it, ControlPlaneUiSource.JSON_LIST) }
    val manuallyAdded = manual.map { entry(it, ControlPlaneUiSource.MANUAL) }
    return (discovered + manuallyAdded).sortedWith(
        compareBy<ControlPlaneUi> { it.status.sortOrder() }
            .thenBy(ControlPlaneUi::url)
    )
}

internal fun List<ControlPlaneUi>.toControlPlaneSettingsUiState(
    showAddDialog: Boolean,
    isEditingDirectory: Boolean,
    newUrl: String,
    addSource: ControlPlaneAddSource,
    jsonDirectoryUrl: String,
    addError: ControlPlaneSettingsError?,
    directoryUrl: String,
    directoryDraft: String,
    directoryError: ControlPlaneDirectoryError?,
    isRefreshing: Boolean,
    isAdding: Boolean,
    isDirectorySyncing: Boolean,
    lastDirectoryCount: Int?,
    manualRemovalError: String?
): ControlPlaneSettingsUiState =
    ControlPlaneSettingsUiState(
        entries = this,
        showAddDialog = showAddDialog,
        isEditingDirectory = isEditingDirectory,
        newUrl = newUrl,
        addSource = addSource,
        jsonDirectoryUrl = jsonDirectoryUrl,
        addError = addError,
        directoryUrl = directoryUrl,
        directoryDraft = directoryDraft,
        directoryError = directoryError,
        isRefreshing = isRefreshing,
        isAdding = isAdding,
        isDirectorySyncing = isDirectorySyncing,
        lastDirectoryCount = lastDirectoryCount,
        manualRemovalError = manualRemovalError
    )

private fun ControlPlaneEndpointStatus.toControlPlaneUiStatus(): ControlPlaneUiStatus =
    when {
        reachability == ControlPlaneReachability.UNREACHABLE -> ControlPlaneUiStatus.UNREACHABLE
        isActive && reachability == ControlPlaneReachability.AVAILABLE -> ControlPlaneUiStatus.ACTIVE
        reachability == ControlPlaneReachability.AVAILABLE -> ControlPlaneUiStatus.AVAILABLE
        else -> ControlPlaneUiStatus.CHECKING
    }

private fun ControlPlaneUiStatus.sortOrder(): Int =
    when (this) {
        ControlPlaneUiStatus.ACTIVE -> 0
        ControlPlaneUiStatus.AVAILABLE -> 1
        ControlPlaneUiStatus.CHECKING -> 2
        ControlPlaneUiStatus.UNREACHABLE -> 3
    }
