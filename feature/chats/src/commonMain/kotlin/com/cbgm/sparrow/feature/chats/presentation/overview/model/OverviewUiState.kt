package com.cbgm.sparrow.feature.chats.presentation.overview.model

import com.cbgm.sparrow.feature.search.presentation.overview.model.MessageSearchResultUi

data class OverviewUiState(
    val conversations: List<ConversationListItemUi> = emptyList(),
    val messageSearchResults: List<MessageSearchResultUi> = emptyList(),
    val isSearchingMessages: Boolean = false,
    val isSemanticSearchAvailable: Boolean = false,
    val activeAutoReplyName: String? = null,
    val waitingForRoute: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = "",
    val searchQuery: String = ""
)
