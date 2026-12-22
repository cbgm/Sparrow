package com.cbgm.sparrow.feature.chats.presentation.common.history.model

data class MessageContextUiState<T>(
    val message: T? = null,
    val canEdit: Boolean = false,
    /** What Copy puts on the clipboard: the message's text, else a voice message's transcript; null for nothing. */
    val copyText: String? = null
)
