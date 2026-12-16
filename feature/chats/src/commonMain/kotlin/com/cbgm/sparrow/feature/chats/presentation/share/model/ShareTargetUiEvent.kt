package com.cbgm.sparrow.feature.chats.presentation.share.model

sealed interface ShareTargetUiEvent {
    data class MediaRemoved(
        val mediaId: String
    ) : ShareTargetUiEvent

    data object Closed : ShareTargetUiEvent
}
