package com.cbgm.sparrow.feature.chats.presentation.notes.model

import com.cbgm.sparrow.feature.chats.presentation.common.history.model.MessageBubbleUi

/** The notes chat: own messages only, newest first, without delivery or security state. */
data class NotesUiState(
    val messages: List<MessageBubbleUi> = emptyList(),
    val isLoading: Boolean = true
)

fun NotesUiState.findMessage(id: String?) = messages.firstOrNull { it.id == id }
