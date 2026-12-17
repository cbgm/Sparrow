package com.cbgm.sparrow.feature.search.presentation.overview

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.feature.search.domain.model.MessageSearchConversationType
import com.cbgm.sparrow.feature.search.domain.usecase.ObserveSemanticSearchStateUseCase
import com.cbgm.sparrow.feature.search.domain.usecase.SearchMessagesUseCase
import com.cbgm.sparrow.feature.search.presentation.component.MessageSearchExecutionState
import com.cbgm.sparrow.feature.search.presentation.component.executeMessageSearchIn
import com.cbgm.sparrow.feature.search.presentation.overview.mapper.toMessageSearchMode
import com.cbgm.sparrow.feature.search.presentation.overview.model.MessageSearchUiEvent
import com.cbgm.sparrow.feature.search.presentation.overview.model.MessageSearchUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class MessageSearchViewModel(
    savedStateHandle: SavedStateHandle? = null,
    observeSemanticSearchState: ObserveSemanticSearchStateUseCase,
    private val searchMessages: SearchMessagesUseCase
) : BaseViewModel() {
    private val conversationId: String? = savedStateHandle?.get<String>("conversationId")
    private val queryFlow = MutableStateFlow("")
    private val cachedSearchState: StateFlow<MessageSearchExecutionState> =
        queryFlow.executeMessageSearchIn(
            scope = viewModelScope,
            searchMessages = searchMessages,
            conversationId = conversationId,
            logTag = "MessageSearchViewModel"
        )

    // Only observeSemanticSearchState() is paused 5s after backgrounding;
    // queryFlow and cachedSearchState are StateFlows in memory and re-emit immediately on resume.
    val uiState: StateFlow<MessageSearchUiState> = combine(
        queryFlow,
        cachedSearchState,
        observeSemanticSearchState()
    ) { rawQuery, executionState, semanticState ->
        MessageSearchUiState(
            query = rawQuery,
            results = if (rawQuery.isBlank()) emptyList() else executionState.results,
            isSearching = executionState.isSearching,
            searchFailed = executionState.searchFailed,
            mode = semanticState.toMessageSearchMode()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = MessageSearchUiState()
    )

    fun onUiEvent(event: MessageSearchUiEvent) {
        when (event) {
            is MessageSearchUiEvent.QueryChanged -> updateQuery(event.query)
            MessageSearchUiEvent.ClearQueryClicked -> updateQuery("")
            is MessageSearchUiEvent.ResultClicked -> openResult(event.messageId)
            MessageSearchUiEvent.BackClicked -> navigator.popBackStack()
        }
    }

    private fun updateQuery(query: String) {
        queryFlow.update { query }
    }

    private fun openResult(messageId: String) {
        val result = uiState.value.results.firstOrNull { it.messageId == messageId } ?: return
        val searchRoute = AppRoute.MessageSearch(conversationId = conversationId)

        when (result.conversationType) {
            MessageSearchConversationType.DIRECT -> {
                val contactId = result.contactId ?: return
                val contactName = result.conversationName ?: return
                navigator.navigateTo(
                    route = AppRoute.Chat(
                        conversationId = result.conversationId,
                        contactId = contactId,
                        contactName = contactName,
                        targetMessageId = result.messageId
                    ),
                    popUpTo = searchRoute,
                    inclusive = true
                )
            }

            MessageSearchConversationType.GROUP ->
                navigator.navigateTo(
                    route = AppRoute.GroupConversation(
                        conversationId = result.conversationId,
                        targetMessageId = result.messageId
                    ),
                    popUpTo = searchRoute,
                    inclusive = true
                )

            MessageSearchConversationType.NOTES ->
                navigator.navigateTo(
                    route = AppRoute.Notes(targetMessageId = result.messageId),
                    popUpTo = searchRoute,
                    inclusive = true
                )
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
