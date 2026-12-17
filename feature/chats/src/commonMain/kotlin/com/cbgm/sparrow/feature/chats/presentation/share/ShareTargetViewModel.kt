package com.cbgm.sparrow.feature.chats.presentation.share

import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverviewContext
import com.cbgm.sparrow.feature.chats.domain.usecase.overview.ObserveConversationOverviewContextUseCase
import com.cbgm.sparrow.feature.chats.presentation.forwarding.mapper.toForwardingSelectionUiState
import com.cbgm.sparrow.feature.chats.presentation.forwarding.model.ForwardingSelectionUiEvent
import com.cbgm.sparrow.feature.chats.presentation.forwarding.model.ForwardingTargetUi
import com.cbgm.sparrow.feature.chats.presentation.share.model.ShareTargetUiEvent
import com.cbgm.sparrow.feature.chats.presentation.share.model.ShareTargetUiState
import com.cbgm.sparrow.feature.contacts.domain.usecase.ObserveContactsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.api.ConversationOrchestrator
import com.cbgm.sparrow.feature.conversationorchestration.api.awaitResult
import com.cbgm.sparrow.feature.conversationorchestration.api.command.DirectConversationCommand
import com.cbgm.sparrow.feature.conversationorchestration.api.command.ForwardTarget
import com.cbgm.sparrow.feature.conversationorchestration.api.model.ConversationFailureException
import com.cbgm.sparrow.feature.conversationorchestration.api.model.ConversationFailureReason
import com.cbgm.sparrow.feature.conversationorchestration.api.model.ConversationResult
import com.cbgm.sparrow.feature.conversationorchestration.api.model.NotesConversation
import com.cbgm.sparrow.feature.media.presentation.mapper.toUi
import com.cbgm.sparrow.feature.share.domain.model.PendingShare
import com.cbgm.sparrow.feature.share.domain.usecase.AssignPendingShareUseCase
import com.cbgm.sparrow.feature.share.domain.usecase.DiscardPendingShareUseCase
import com.cbgm.sparrow.feature.share.domain.usecase.ObservePendingShareUseCase
import com.cbgm.sparrow.feature.share.domain.usecase.RemovePendingShareMediaUseCase
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_chats_contact_blocked
import com.cbgm.sparrow.resources.feature_notes_title
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/**
 * "Send to" for what another app shared: the user picks a chat or a contact, and that chat opens with the shared
 * content in its composer. Nothing is sent from here.
 */
class ShareTargetViewModel(
    observeConversationContext: ObserveConversationOverviewContextUseCase,
    observeContacts: ObserveContactsUseCase,
    observePendingShare: ObservePendingShareUseCase,
    private val assignPendingShare: AssignPendingShareUseCase,
    private val discardPendingShare: DiscardPendingShareUseCase,
    private val removePendingShareMedia: RemovePendingShareMediaUseCase,
    private val orchestrator: ConversationOrchestrator
) : BaseViewModel() {
    private val searchQuery = MutableStateFlow("")
    private var conversations = ConversationOverviewContext(emptyList())
    private var opening = false
    private var handedOver = false
    private var shown = false

    val uiState: StateFlow<ShareTargetUiState> =
        combine(
            observeConversationContext().onEach { context -> conversations = context },
            observeContacts.listed(),
            observePendingShare().onEach(::closeWhenGone),
            searchQuery
        ) { context, contacts, share, query ->
            ShareTargetUiState(
                selection = toForwardingSelectionUiState(context, contacts, query, getString(Res.string.feature_notes_title)),
                sharedMedia = share?.content?.media.orEmpty().map { it.toUi() },
                sharedText = share?.content?.text.orEmpty(),
                preparingCount = share?.remainingCount ?: 0
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ShareTargetUiState()
        )

    fun onSelectionEvent(event: ForwardingSelectionUiEvent) {
        when (event) {
            is ForwardingSelectionUiEvent.SearchQueryChanged -> searchQuery.value = event.query
            is ForwardingSelectionUiEvent.TargetClicked -> open(event.target)
        }
    }

    fun onUiEvent(event: ShareTargetUiEvent) {
        when (event) {
            is ShareTargetUiEvent.MediaRemoved -> viewModelScope.launch { removePendingShareMedia(event.mediaId) }
            ShareTargetUiEvent.Closed -> close()
        }
    }

    private fun open(target: ForwardingTargetUi) {
        if (opening) return
        opening = true
        viewModelScope.launch {
            try {
                when (val forwardTarget = target.target) {
                    is ForwardTarget.DirectConversation -> {
                        val conversation = conversations.conversations.firstOrNull { it.id == forwardTarget.conversationId } ?: return@launch
                        openChat(conversation.id, conversation.contactId, conversation.displayName)
                    }

                    is ForwardTarget.GroupConversation -> {
                        handedOver = true
                        assignPendingShare(forwardTarget.groupId)
                        navigator.navigateTo(AppRoute.GroupConversation(forwardTarget.groupId), popUpTo = AppRoute.Main)
                    }

                    is ForwardTarget.Notes -> {
                        handedOver = true
                        assignPendingShare(NotesConversation.ID)
                        navigator.navigateTo(AppRoute.Notes(), popUpTo = AppRoute.Main)
                    }

                    is ForwardTarget.Contact ->
                        orchestrator.awaitResult(DirectConversationCommand.OpenConversation(forwardTarget.contactId))
                            .onSuccess { result ->
                                val conversationId = (result as? ConversationResult.ConversationOpened)?.conversationId ?: return@onSuccess
                                openChat(conversationId, forwardTarget.contactId, target.displayName)
                            }.onFailure { error -> showBlockedContact(error) }
                }
            } finally {
                opening = false
            }
        }
    }

    // Nothing of the share could be copied after all: "Send to" closes, the error says why.
    private fun closeWhenGone(share: PendingShare?) {
        if (share != null) {
            shown = true
        } else if (shown && !handedOver) {
            navigator.popBackStack()
        }
    }

    private fun openChat(
        conversationId: String,
        contactId: String,
        contactName: String
    ) {
        handedOver = true
        assignPendingShare(conversationId)
        navigator.navigateTo(AppRoute.Chat(conversationId, contactId, contactName), popUpTo = AppRoute.Main)
    }

    /** A blocked contact is not an error: the user is told and the share stays until another chat is picked. */
    private suspend fun showBlockedContact(error: Throwable) {
        if ((error as? ConversationFailureException)?.failure?.reason != ConversationFailureReason.CONTACT_BLOCKED) {
            SparrowLog.error("ShareTargetViewModel", "Chat for the share not opened", error)
            return
        }
        SparrowLog.hint(getString(Res.string.feature_chats_contact_blocked))
    }

    private fun close() {
        handedOver = true
        viewModelScope.launch {
            discardPendingShare()
            navigator.popBackStack()
        }
    }
}
