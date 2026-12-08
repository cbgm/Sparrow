package com.cbgm.sparrow.feature.chats.presentation.direct

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cbgm.sparrow.core.ui.component.SparrowOverlayHost
import com.cbgm.sparrow.core.ui.theme.spacing
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.chats.presentation.direct.model.DirectConversationUiEvent
import com.cbgm.sparrow.feature.chats.presentation.forwarding.ForwardingSelectionRoute
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_chats_reconnect_queued
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.coroutines.cancellation.CancellationException

@Composable
fun DirectConversationRoute(
    contactId: String,
    modifier: Modifier = Modifier,
    targetMessageId: String? = null,
    savedStateHandle: SavedStateHandle,
    viewModel: DirectConversationViewModel = koinViewModel(
        parameters = { parametersOf(savedStateHandle) }
    )
) {
    val conversationState by viewModel.conversationState.collectAsStateWithLifecycle()
    val composerState by viewModel.composerState.collectAsStateWithLifecycle()
    val contextState by viewModel.contextState.collectAsStateWithLifecycle()
    val indicatorState by viewModel.indicatorState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()
    val waitingForRoute by viewModel.waitingForRoute.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val reconnectSuccessText = stringResource(Res.string.feature_chats_reconnect_queued)
    var reconnectBusy by remember { mutableStateOf(false) }

    LaunchedEffect(contactId) {
        viewModel.markConversationRead()
    }

    DisposableEffect(contactId) {
        onDispose(viewModel::stopIndicator)
    }

    // The process may end while the app is in the background: the draft is saved right away, not a second later.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.saveDraft()
    }

    val incomingMessageIds =
        conversationState.messages
            .asSequence()
            .filterNot { message -> message.isMine }
            .map { message -> message.id }
            .toList()

    LaunchedEffect(incomingMessageIds) {
        if (incomingMessageIds.isNotEmpty()) {
            viewModel.markConversationRead()
        }
    }

    var forwardingMessageId by rememberSaveable { mutableStateOf<String?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        DirectConversationScreen(
            uiState = conversationState,
            composerState = composerState,
            contextState = contextState,
            indicatorState = indicatorState,
            historyState = historyState,
            waitingForRoute = waitingForRoute,
            onUiEvent = viewModel::onUiEvent,
            reconnectBusy = reconnectBusy,
            onReconnectRequested = {
                if (!reconnectBusy) {
                    reconnectBusy = true
                    scope.launch {
                        try {
                            viewModel.requestReconnect().fold(
                                onSuccess = { SparrowLog.hint(reconnectSuccessText) },
                                onFailure = {
                                    SparrowLog.error("DirectConversationRoute", "Could not queue a new invitation", it)
                                }
                            )
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            SparrowLog.error("DirectConversationRoute", "Could not queue a new invitation", error)
                        } finally {
                            reconnectBusy = false
                        }
                    }
                }
            },
            onForwardMessageRequested = { messageId -> forwardingMessageId = messageId },
            targetMessageId = targetMessageId,
            modifier = Modifier.fillMaxSize()
        )

        SparrowOverlayHost(
            visible = forwardingMessageId != null,
            onDismissRequest = { forwardingMessageId = null },
            horizontalPadding = MaterialTheme.spacing.zero,
            topPadding = MaterialTheme.spacing.times(6)
        ) { dismissOverlay ->
            ForwardingSelectionRoute(
                onTargetSelected = { target ->
                    forwardingMessageId?.let { messageId ->
                        dismissOverlay()
                        forwardingMessageId = null
                        viewModel.onUiEvent(
                            DirectConversationUiEvent.ForwardMessage(
                                messageId = messageId,
                                target = target
                            )
                        )
                    }
                },
                onBack = {
                    dismissOverlay()
                    forwardingMessageId = null
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
