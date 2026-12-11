package com.cbgm.sparrow.feature.chats.presentation.overview.model

import com.cbgm.sparrow.feature.search.presentation.overview.model.MessageSearchResultUi

sealed interface OverviewUiEvent {
    data object AutoReplyClicked : OverviewUiEvent

    data class ChatClicked(
        val chat: ConversationListItemUi
    ) : OverviewUiEvent

    data class MessageResultClicked(
        val message: MessageSearchResultUi
    ) : OverviewUiEvent

    data class DeleteConversation(
        val conversationId: String
    ) : OverviewUiEvent

    data class SearchQueryChanged(
        val query: String
    ) : OverviewUiEvent

    data object ErrorDismissed : OverviewUiEvent
}
