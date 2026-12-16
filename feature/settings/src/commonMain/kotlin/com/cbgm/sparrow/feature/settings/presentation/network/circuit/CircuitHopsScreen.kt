package com.cbgm.sparrow.feature.settings.presentation.network.circuit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.cbgm.sparrow.core.ui.component.SparrowLazyScaffold
import com.cbgm.sparrow.core.ui.component.SparrowRadio
import com.cbgm.sparrow.core.ui.component.SparrowSlider
import com.cbgm.sparrow.core.ui.component.SparrowSwitch
import com.cbgm.sparrow.core.ui.component.SparrowTopBar
import com.cbgm.sparrow.core.ui.component.screenHorizontalPadding
import com.cbgm.sparrow.core.ui.component.screenListPadding
import com.cbgm.sparrow.core.ui.device.background.BackgroundRestrictionHelp
import com.cbgm.sparrow.core.ui.icon.SparrowIcons
import com.cbgm.sparrow.core.ui.theme.Dimens
import com.cbgm.sparrow.core.ui.theme.SparrowTheme
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.core.ui.theme.warning
import com.cbgm.sparrow.feature.messaging.domain.model.ConnectionMode
import com.cbgm.sparrow.feature.messaging.domain.model.RouteProtection
import com.cbgm.sparrow.feature.settings.presentation.network.circuit.component.CircuitHopsGraphic
import com.cbgm.sparrow.feature.settings.presentation.network.circuit.model.CircuitHopsUiEvent
import com.cbgm.sparrow.feature.settings.presentation.network.circuit.model.CircuitHopsUiState
import com.cbgm.sparrow.feature.settings.presentation.network.circuit.model.CircuitUiStatus
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_receiving_always
import com.cbgm.sparrow.resources.feature_receiving_always_consequence
import com.cbgm.sparrow.resources.feature_receiving_check
import com.cbgm.sparrow.resources.feature_receiving_check_consequence
import com.cbgm.sparrow.resources.feature_receiving_ios_note
import com.cbgm.sparrow.resources.feature_receiving_title
import com.cbgm.sparrow.resources.feature_receiving_while_open
import com.cbgm.sparrow.resources.feature_receiving_while_open_consequence
import com.cbgm.sparrow.resources.feature_receiving_why_text
import com.cbgm.sparrow.resources.feature_settings_circuit
import com.cbgm.sparrow.resources.feature_settings_circuit_count
import com.cbgm.sparrow.resources.feature_settings_circuit_count_hint
import com.cbgm.sparrow.resources.feature_settings_circuit_count_open
import com.cbgm.sparrow.resources.feature_settings_circuit_estimate
import com.cbgm.sparrow.resources.feature_settings_circuit_fewer
import com.cbgm.sparrow.resources.feature_settings_circuit_hint
import com.cbgm.sparrow.resources.feature_settings_circuit_hops
import com.cbgm.sparrow.resources.feature_settings_circuit_hops_unavailable
import com.cbgm.sparrow.resources.feature_settings_circuit_operators_fewer
import com.cbgm.sparrow.resources.feature_settings_circuit_protection_direct_text
import com.cbgm.sparrow.resources.feature_settings_circuit_protection_direct_title
import com.cbgm.sparrow.resources.feature_settings_circuit_protection_reduced_text
import com.cbgm.sparrow.resources.feature_settings_circuit_protection_reduced_title
import com.cbgm.sparrow.resources.feature_settings_circuit_protection_waiting_text
import com.cbgm.sparrow.resources.feature_settings_circuit_protection_waiting_title
import com.cbgm.sparrow.resources.feature_settings_circuit_send_directly
import com.cbgm.sparrow.resources.feature_settings_circuit_send_directly_off
import com.cbgm.sparrow.resources.feature_settings_circuit_send_directly_on
import com.cbgm.sparrow.resources.feature_settings_circuit_status_building
import com.cbgm.sparrow.resources.feature_settings_circuit_status_connected
import com.cbgm.sparrow.resources.feature_settings_circuit_status_unavailable
import com.cbgm.sparrow.resources.feature_settings_decoy_count
import com.cbgm.sparrow.resources.feature_settings_decoy_count_hint
import com.cbgm.sparrow.resources.feature_settings_decoy_count_off
import com.cbgm.sparrow.resources.feature_settings_onion_circuit_summary_combined
import com.cbgm.sparrow.resources.feature_settings_onion_circuits_count
import com.cbgm.sparrow.resources.feature_settings_onion_decoys_count
import com.cbgm.sparrow.resources.feature_settings_onion_hops_count
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
fun CircuitHopsScreen(
    uiState: CircuitHopsUiState,
    onUiEvent: (CircuitHopsUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    SparrowLazyScaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { containerColor ->
            CircuitHopsTopBar(
                containerColor = containerColor,
                onBack = { onUiEvent(CircuitHopsUiEvent.BackClicked) }
            )
        }
    ) { innerPadding, listState ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = screenListPadding(innerPadding),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.base)
        ) {
            item(key = "graphic") {
                Column(modifier = Modifier.padding(screenHorizontalPadding())) {
                    val summaryText = rememberCircuitSummaryText(
                        hopCount = uiState.selectedHopCount,
                        circuitCount = uiState.selectedCircuitCount,
                        decoyCount = uiState.selectedDecoyCount
                    )
                    Text(
                        text = if (uiState.status == CircuitUiStatus.Unavailable) {
                            stringResource(Res.string.feature_settings_circuit_hops_unavailable)
                        } else {
                            summaryText
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    CircuitHopsGraphic(
                        uiState = uiState,
                        modifier = Modifier.padding(vertical = MaterialTheme.spacing.small)
                    )
                }
            }
            if (uiState.protection != RouteProtection.PROTECTED) {
                item(key = "protection") {
                    Box(modifier = Modifier.padding(screenHorizontalPadding())) {
                        ProtectionNotice(uiState = uiState)
                    }
                }
            }
            item(key = "hint") {
                Text(
                    text = stringResource(Res.string.feature_settings_circuit_hint),
                    modifier = Modifier.padding(screenHorizontalPadding()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item(key = "hops") {
                HopCountChooser(uiState = uiState, onUiEvent = onUiEvent)
            }
            item(key = "circuits") {
                CircuitCountChooser(uiState = uiState, onUiEvent = onUiEvent)
            }
            item(key = "decoys") {
                DecoyCountChooser(uiState = uiState, onUiEvent = onUiEvent)
            }
            item(key = "fallback") {
                FallbackChooser(uiState = uiState, onUiEvent = onUiEvent)
            }
            item(key = "receiving") {
                ConnectionModeChooser(uiState = uiState, onUiEvent = onUiEvent)
            }
        }
    }
}

@Composable
private fun rememberCircuitSummaryText(
    hopCount: Int,
    circuitCount: Int,
    decoyCount: Int
): String {
    val hopsText = pluralStringResource(Res.plurals.feature_settings_onion_hops_count, hopCount, hopCount)
    val circuitsText = pluralStringResource(Res.plurals.feature_settings_onion_circuits_count, circuitCount, circuitCount)
    val decoysText = pluralStringResource(Res.plurals.feature_settings_onion_decoys_count, decoyCount, decoyCount)

    return stringResource(
        Res.string.feature_settings_onion_circuit_summary_combined,
        hopsText,
        circuitsText,
        decoysText
    )
}

@Composable
private fun HopCountChooser(
    uiState: CircuitHopsUiState,
    onUiEvent: (CircuitHopsUiEvent) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(screenHorizontalPadding())
            .padding(vertical = MaterialTheme.spacing.base),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
    ) {
        Text(
            text = stringResource(
                Res.string.feature_settings_circuit_hops,
                uiState.selectedHopCount
            ),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        SparrowSlider(
            value = uiState.selectedHopCount.toFloat(),
            onValueChange = { value -> onUiEvent(CircuitHopsUiEvent.HopCountChanged(value.roundToInt())) },
            onValueChangeFinished = { onUiEvent(CircuitHopsUiEvent.HopCountChosen) },
            valueRange = uiState.minimumHopCount.toFloat()..uiState.maximumHopCount.toFloat(),
            steps = uiState.maximumHopCount - uiState.minimumHopCount - 1
        )
        StatusLine(text = statusText(uiState.status))
        uiState.estimatedLatencyMilliseconds?.let { estimate ->
            StatusLine(
                text = stringResource(
                    Res.string.feature_settings_circuit_estimate,
                    estimate.toInt(),
                    uiState.selectedHopCount
                )
            )
        }
        (uiState.status as? CircuitUiStatus.Connected)
            ?.takeIf { connected -> connected.hopCount < connected.requestedHopCount }
            ?.let { connected ->
                StatusLine(
                    text = stringResource(
                        Res.string.feature_settings_circuit_fewer,
                        connected.hopCount,
                        connected.requestedHopCount
                    ),
                    color = MaterialTheme.colorScheme.error
                )
            }
    }
}

@Composable
private fun CircuitCountChooser(
    uiState: CircuitHopsUiState,
    onUiEvent: (CircuitHopsUiEvent) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(screenHorizontalPadding())
            .padding(vertical = MaterialTheme.spacing.base),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
    ) {
        Text(
            text = stringResource(
                Res.string.feature_settings_circuit_count,
                uiState.selectedCircuitCount
            ),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        SparrowSlider(
            value = uiState.selectedCircuitCount.toFloat(),
            onValueChange = { value -> onUiEvent(CircuitHopsUiEvent.CircuitCountChanged(value.roundToInt())) },
            valueRange = uiState.minimumCircuitCount.toFloat()..uiState.maximumCircuitCount.toFloat(),
            steps = uiState.maximumCircuitCount - uiState.minimumCircuitCount - 1
        )
        StatusLine(text = stringResource(Res.string.feature_settings_circuit_count_hint))
        (uiState.status as? CircuitUiStatus.Connected)?.let { connected ->
            StatusLine(
                text = stringResource(
                    Res.string.feature_settings_circuit_count_open,
                    connected.circuitsUp,
                    connected.requestedCircuitCount
                )
            )
        }
        (uiState.status as? CircuitUiStatus.Connected)
            ?.takeIf { connected -> connected.sessionOperators < connected.circuitsUp }
            ?.let { connected ->
                StatusLine(
                    text = stringResource(
                        Res.string.feature_settings_circuit_operators_fewer,
                        connected.sessionOperators,
                        connected.circuitsUp
                    ),
                    color = MaterialTheme.colorScheme.error
                )
            }
    }
}

@Composable
private fun DecoyCountChooser(
    uiState: CircuitHopsUiState,
    onUiEvent: (CircuitHopsUiEvent) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(screenHorizontalPadding())
            .padding(vertical = MaterialTheme.spacing.base),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
    ) {
        Text(
            text =
                if (uiState.selectedDecoyCount == 0) {
                    stringResource(Res.string.feature_settings_decoy_count_off)
                } else {
                    stringResource(
                        Res.string.feature_settings_decoy_count,
                        uiState.selectedDecoyCount
                    )
                },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        SparrowSlider(
            value = uiState.selectedDecoyCount.toFloat(),
            onValueChange = { value -> onUiEvent(CircuitHopsUiEvent.DecoyCountChanged(value.roundToInt())) },
            valueRange = uiState.minimumDecoyCount.toFloat()..uiState.maximumDecoyCount.toFloat(),
            steps = uiState.maximumDecoyCount - uiState.minimumDecoyCount - 1
        )
        StatusLine(text = stringResource(Res.string.feature_settings_decoy_count_hint))
    }
}

@Composable
private fun FallbackChooser(
    uiState: CircuitHopsUiState,
    onUiEvent: (CircuitHopsUiEvent) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(screenHorizontalPadding())
            .padding(vertical = MaterialTheme.spacing.base),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.base)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.feature_settings_circuit_send_directly),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            StatusLine(text = stringResource(fallbackExplanation(uiState.sendsDirectlyWithoutCircuit)))
        }
        SparrowSwitch(
            checked = uiState.sendsDirectlyWithoutCircuit,
            onCheckedChange = { checked -> onUiEvent(CircuitHopsUiEvent.SendDirectlyChanged(checked)) }
        )
    }
}

/** How messages reach the device while Sparrow is closed: the same choices as in onboarding, plus checking now and then. */
@Composable
private fun ConnectionModeChooser(
    uiState: CircuitHopsUiState,
    onUiEvent: (CircuitHopsUiEvent) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = MaterialTheme.spacing.base),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
    ) {
        Text(
            text = stringResource(Res.string.feature_receiving_title),
            modifier = Modifier.padding(screenHorizontalPadding()),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (uiState.connectsWhileClosed) {
            CONNECTION_CHOICES.forEach { (mode, texts) ->
                ConnectionModeRow(
                    title = stringResource(texts.first),
                    consequence = stringResource(texts.second),
                    selected = uiState.connectionMode == mode,
                    onClick = { onUiEvent(CircuitHopsUiEvent.ConnectionModeChanged(mode)) }
                )
            }
            StatusLine(text = stringResource(Res.string.feature_receiving_why_text), modifier = Modifier.padding(screenHorizontalPadding()))
            if (uiState.connectionMode == ConnectionMode.ALWAYS_CONNECTED) {
                BackgroundRestrictionHelp(modifier = Modifier.padding(screenHorizontalPadding()))
            }
        } else {
            StatusLine(text = stringResource(Res.string.feature_receiving_ios_note), modifier = Modifier.padding(screenHorizontalPadding()))
        }
    }
}

@Composable
private fun ConnectionModeRow(
    title: String,
    consequence: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(screenHorizontalPadding()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
    ) {
        SparrowRadio(selected = selected, onClick = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            StatusLine(text = consequence)
        }
    }
}

private val CONNECTION_CHOICES =
    listOf(
        ConnectionMode.ALWAYS_CONNECTED to (Res.string.feature_receiving_always to Res.string.feature_receiving_always_consequence),
        ConnectionMode.WHILE_OPEN to (Res.string.feature_receiving_while_open to Res.string.feature_receiving_while_open_consequence),
        ConnectionMode.CHECK_PERIODICALLY to (Res.string.feature_receiving_check to Res.string.feature_receiving_check_consequence)
    )

private fun fallbackExplanation(sendsDirectly: Boolean): StringResource =
    if (sendsDirectly) {
        Res.string.feature_settings_circuit_send_directly_on
    } else {
        Res.string.feature_settings_circuit_send_directly_off
    }

@Composable
private fun statusText(status: CircuitUiStatus): String =
    when (status) {
        CircuitUiStatus.Building -> stringResource(Res.string.feature_settings_circuit_status_building)
        CircuitUiStatus.Unavailable -> stringResource(Res.string.feature_settings_circuit_status_unavailable)
        is CircuitUiStatus.Connected ->
            stringResource(
                Res.string.feature_settings_circuit_status_connected,
                status.hopCount,
                status.latencyMilliseconds.toInt()
            )
    }

/** Why the shield in the chats is not quiet: fewer hops than chosen, no circuit, or requests going out directly. */
@Composable
private fun ProtectionNotice(uiState: CircuitHopsUiState) {
    val connected = uiState.status as? CircuitUiStatus.Connected
    val (title, description) =
        when {
            uiState.protection == RouteProtection.DIRECT ->
                stringResource(Res.string.feature_settings_circuit_protection_direct_title) to
                    stringResource(Res.string.feature_settings_circuit_protection_direct_text)
            connected != null ->
                stringResource(Res.string.feature_settings_circuit_protection_reduced_title, connected.hopCount, connected.requestedHopCount) to
                    stringResource(Res.string.feature_settings_circuit_protection_reduced_text)
            else ->
                stringResource(Res.string.feature_settings_circuit_protection_waiting_title) to
                    stringResource(Res.string.feature_settings_circuit_protection_waiting_text)
        }
    val accent = if (uiState.protection == RouteProtection.DIRECT) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.warning
    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        Icon(
            imageVector = SparrowIcons.ShieldAlert,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(Dimens.TopBar.iconSize)
        )
        Column {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = accent)
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatusLine(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Text(text = text, modifier = modifier, style = MaterialTheme.typography.bodySmall, color = color)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CircuitHopsTopBar(
    containerColor: Color,
    onBack: () -> Unit
) {
    SparrowTopBar(
        title = {
            Text(
                text = stringResource(Res.string.feature_settings_circuit),
                style = MaterialTheme.typography.titleSmall
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(imageVector = SparrowIcons.ArrowBack, contentDescription = null)
            }
        },
        containerColor = containerColor
    )
}

@Preview
@Composable
private fun CircuitHopsScreenPreview() {
    SparrowTheme {
        CircuitHopsScreen(
            uiState = CircuitHopsUiState(
                selectedHopCount = 3,
                status = CircuitUiStatus.Connected(
                    hopCount = 2,
                    requestedHopCount = 3,
                    latencyMilliseconds = 180
                ),
                estimatedLatencyMilliseconds = 270
            ),
            onUiEvent = {}
        )
    }
}
