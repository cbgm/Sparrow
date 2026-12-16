package com.cbgm.sparrow.feature.chats.presentation.share.model

import com.cbgm.sparrow.feature.chats.presentation.forwarding.model.ForwardingSelectionUiState
import com.cbgm.sparrow.feature.media.presentation.model.MediaSelectionUi

data class ShareTargetUiState(
    val selection: ForwardingSelectionUiState = ForwardingSelectionUiState.Loading(),
    val sharedMedia: List<MediaSelectionUi> = emptyList(),
    val sharedText: String = "",
    val preparingCount: Int = 0
)
