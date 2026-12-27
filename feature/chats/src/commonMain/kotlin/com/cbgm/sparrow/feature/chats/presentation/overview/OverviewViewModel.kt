package com.cbgm.sparrow.feature.chats.presentation.overview

import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.error.userFacingError
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.logging.ChatOpenTrace
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.autoreply.domain.usecase.ObserveActiveAutoReplyUseCase
import com.cbgm.sparrow.feature.chats.domain.usecase.draft.DeleteConversationDraftUseCase
import com.cbgm.sparrow.feature.chats.domain.usecase.overview.ObserveConversationOverviewContextUseCase
import com.cbgm.sparrow.feature.chats.presentation.overview.mapper.toOverviewUiState
import com.cbgm.sparrow.feature.chats.presentation.overview.model.ConversationListItemUi
import com.cbgm.sparrow.feature.chats.presentation.overview.model.OverviewUiEvent
import com.cbgm.sparrow.feature.chats.presentation.overview.model.OverviewUiState
import com.cbgm.sparrow.feature.conversationorchestration.api.ConversationOrchestrator
import com.cbgm.sparrow.feature.conversationorchestration.api.awaitResult
import com.cbgm.sparrow.feature.conversationorchestration.api.command.DirectConversationCommand
import com.cbgm.sparrow.feature.conversationorchestration.api.command.GroupAdministrationCommand
import com.cbgm.sparrow.feature.membership.domain.model.GroupLeaveRequirement
import com.cbgm.sparrow.feature.membership.domain.usecase.GetGroupLeaveRequirementUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveWaitingForRouteUseCase
import com.cbgm.sparrow.feature.search.domain.model.MessageSearchConversationType
import com.cbgm.sparrow.feature.search.domain.usecase.SearchMessagesUseCase
import com.cbgm.sparrow.feature.search.presentation.component.MessageSearchExecutionState
import com.cbgm.sparrow.feature.search.presentation.component.executeMessageSearchIn
import com.cbgm.sparrow.feature.search.presentation.overview.model.MessageSearchResultUi
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_chats_error_chat_delete_failed
import com.cbgm.sparrow.resources.feature_chats_error_group_delete_failed
import com.cbgm.sparrow.resources.feature_chats_error_group_leave_check_failed
import com.cbgm.sparrow.resources.feature_notes_title
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class OverviewViewModel(
    observeConversationContext: ObserveConversationOverviewContextUseCase,
    observeActiveAutoReply: ObserveActiveAutoReplyUseCase,
    private val orchestrator: ConversationOrchestrator,
    private val getGroupLeaveRequirement: GetGroupLeaveRequirementUseCase,
    observeWaitingForRoute: ObserveWaitingForRouteUseCase,
    private val deleteConversationDraft: DeleteConversationDraftUseCase,
    private val searchMessages: SearchMessagesUseCase
) : BaseViewModel() {
    private val logger = SparrowLog.withTag("OverviewViewModel")
    private val error = MutableStateFlow<String?>(null)
    private val queryFlow = MutableStateFlow("")
    private val cachedSearchState: StateFlow<MessageSearchExecutionState> =
        queryFlow.executeMessageSearchIn(
            scope = viewModelScope,
            searchMessages = searchMessages,
            logTag = "OverviewViewModel"
        )

    private val searchCombinedFlow = combine(queryFlow, cachedSearchState) { query, state ->
        query to state
    }

    val uiState: StateFlow<OverviewUiState> =
        combine(
            observeConversationContext(),
            observeActiveAutoReply(),
            observeWaitingForRoute(),
            error,
            searchCombinedFlow
        ) { context, activeAutoReply, waitingForRoute, currentError, (query, searchState) ->
            val isSearching = query.isNotBlank()

            val matchingMessages = if (isSearching) {
                searchState.results
            } else {
                emptyList()
            }

            val state =
                context.conversations.toOverviewUiState(
                    notesName = getString(Res.string.feature_notes_title),
                    activeAutoReplyName = activeAutoReply?.name,
                    waitingForRoute = waitingForRoute,
                    error = currentError
                )
            state.copy(
                conversations =
                    if (isSearching) {
                        state.conversations.filter { chat -> chat.contactName.contains(query, ignoreCase = true) }
                    } else {
                        state.conversations
                    },
                searchQuery = query,
                messageSearchResults = matchingMessages,
                isSearchingMessages = isSearching && searchState.isSearching
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = OverviewUiState(isLoading = true)
        )

    fun onUiEvent(event: OverviewUiEvent) {
        when (event) {
            OverviewUiEvent.AutoReplyClicked -> navigator.navigateTo(AppRoute.AutoReplySettings)
            is OverviewUiEvent.ChatClicked -> openChat(event.chat)
            is OverviewUiEvent.MessageResultClicked -> openMessageResult(event.message)
            is OverviewUiEvent.DeleteConversation -> deleteConversation(event.conversationId)
            is OverviewUiEvent.SearchQueryChanged -> updateQuery(event.query)
            OverviewUiEvent.ErrorDismissed -> error.value = null
        }
    }

    private fun updateQuery(query: String) {
        queryFlow.update { query }
    }

    private fun openMessageResult(result: MessageSearchResultUi) {
        when (result.conversationType) {
            MessageSearchConversationType.DIRECT -> {
                val contactId = result.contactId ?: return
                val contactName = result.conversationName ?: return
                ChatOpenTrace.begin("direct")
                navigator.navigateTo(
                    AppRoute.Chat(
                        conversationId = result.conversationId,
                        contactId = contactId,
                        contactName = contactName,
                        targetMessageId = result.messageId
                    )
                )
            }

            MessageSearchConversationType.NOTES ->
                navigator.navigateTo(AppRoute.Notes(targetMessageId = result.messageId))

            MessageSearchConversationType.GROUP -> {
                ChatOpenTrace.begin("group")
                navigator.navigateTo(
                    AppRoute.GroupConversation(
                        conversationId = result.conversationId,
                        targetMessageId = result.messageId
                    )
                )
            }
        }
    }

    private fun openChat(chat: ConversationListItemUi) {
        if (chat.isNotes) {
            navigator.navigateTo(AppRoute.Notes())
            return
        }
        val route =
            if (chat.isGroup) {
                AppRoute.GroupConversation(chat.conversationId)
            } else {
                AppRoute.Chat(chat.conversationId, chat.contactId, chat.contactName)
            }
        ChatOpenTrace.begin(if (chat.isGroup) "group" else "direct")
        navigator.navigateTo(route)
    }

    private fun deleteConversation(conversationId: String) {
        // The notes chat stays; single notes are deleted inside it.
        val chat = currentConversation(conversationId)?.takeUnless(ConversationListItemUi::isNotes) ?: return
        viewModelScope.launch {
            if (chat.isGroup) {
                deleteGroup(chat)
            } else {
                orchestrator.awaitResult(DirectConversationCommand.DeleteConversation(conversationId))
                    .onSuccess { discardDraft(conversationId) }
                    .onFailure { failure ->
                        error.value = userFacingError(
                            "OverviewViewModel",
                            failure,
                            Res.string.feature_chats_error_chat_delete_failed
                        )
                    }
            }
        }
    }

    private suspend fun deleteGroup(chat: ConversationListItemUi) {
        val requirement = getGroupLeaveRequirement(chat.conversationId)
            .getOrElse { failure ->
                error.value = userFacingError(
                    "OverviewViewModel",
                    failure,
                    Res.string.feature_chats_error_group_leave_check_failed
                )
                return
            }
        if (requirement is GroupLeaveRequirement.PromoteAdminFirst) {
            navigator.navigateTo(AppRoute.GroupDetails(chat.conversationId, requestLeave = true))
            return
        }
        orchestrator.awaitResult(GroupAdministrationCommand.DeleteGroup(chat.conversationId))
            .onSuccess { discardDraft(chat.conversationId) }
            .onFailure { failure ->
                error.value = userFacingError(
                    "OverviewViewModel",
                    failure,
                    Res.string.feature_chats_error_group_delete_failed
                )
            }
    }

    // The draft goes with the chat; one left behind is no reason to tell the user.
    private suspend fun discardDraft(conversationId: String) {
        deleteConversationDraft(conversationId).onFailure { logger.error(it) { "Could not delete the draft of a deleted chat" } }
    }

    private fun currentConversation(conversationId: String): ConversationListItemUi? =
        uiState.value.conversations.firstOrNull { it.conversationId == conversationId }
}
