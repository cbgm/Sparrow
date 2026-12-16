package com.cbgm.sparrow.feature.chats.presentation.share

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.cbgm.sparrow.feature.chats.presentation.forwarding.ForwardingSelectionScreen
import com.cbgm.sparrow.feature.chats.presentation.share.component.SharedContentPreview
import com.cbgm.sparrow.feature.chats.presentation.share.model.ShareTargetUiEvent
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_chats_share_send_to
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ShareTargetRoute(
    modifier: Modifier = Modifier,
    viewModel: ShareTargetViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Leaving "Send to" drops the share, the same as closing it.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        onBackCompleted = { viewModel.onUiEvent(ShareTargetUiEvent.Closed) }
    )

    ForwardingSelectionScreen(
        uiState = uiState.selection,
        onUiEvent = viewModel::onSelectionEvent,
        onBack = { viewModel.onUiEvent(ShareTargetUiEvent.Closed) },
        modifier = modifier.fillMaxSize(),
        title = stringResource(Res.string.feature_chats_share_send_to),
        topBarWindowInsets = TopAppBarDefaults.windowInsets,
        header = {
            SharedContentPreview(
                media = uiState.sharedMedia,
                text = uiState.sharedText,
                preparingCount = uiState.preparingCount,
                onRemoveMedia = { mediaId -> viewModel.onUiEvent(ShareTargetUiEvent.MediaRemoved(mediaId)) }
            )
        }
    )
}
