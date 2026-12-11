package com.cbgm.sparrow.feature.search.presentation.component

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.search.domain.usecase.SearchMessagesUseCase
import com.cbgm.sparrow.feature.search.presentation.overview.mapper.toMessageSearchResultUi
import com.cbgm.sparrow.feature.search.presentation.overview.model.MessageSearchResultUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

data class MessageSearchExecutionState(
    val results: List<MessageSearchResultUi> = emptyList(),
    val isSearching: Boolean = false,
    val searchFailed: Boolean = false
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
fun Flow<String>.executeMessageSearchIn(
    scope: CoroutineScope,
    searchMessages: SearchMessagesUseCase,
    conversationId: String? = null,
    debounceDuration: Duration = 250.milliseconds,
    logTag: String = "MessageSearch"
): StateFlow<MessageSearchExecutionState> {
    val cachedState = MutableStateFlow(MessageSearchExecutionState())

    this
        .debounce(debounceDuration)
        .map { it.trim() }
        .distinctUntilChanged()
        .flatMapLatest { query ->
            if (query.isBlank()) {
                flowOf(MessageSearchExecutionState())
            } else {
                flow {
                    emit(cachedState.value.copy(isSearching = true, searchFailed = false))
                    searchMessages(query = query, conversationId = conversationId).fold(
                        onSuccess = { domainResults ->
                            emit(
                                MessageSearchExecutionState(
                                    results = domainResults.map { it.toMessageSearchResultUi() },
                                    isSearching = false,
                                    searchFailed = false
                                )
                            )
                        },
                        onFailure = { failure ->
                            if (failure is CancellationException) throw failure
                            SparrowLog.error(logTag, "Message search failed", failure)
                            emit(
                                MessageSearchExecutionState(
                                    results = emptyList(),
                                    isSearching = false,
                                    searchFailed = true
                                )
                            )
                        }
                    )
                }
            }
        }
        .onEach { newState -> cachedState.value = newState }
        .launchIn(scope)

    return cachedState.asStateFlow()
}
