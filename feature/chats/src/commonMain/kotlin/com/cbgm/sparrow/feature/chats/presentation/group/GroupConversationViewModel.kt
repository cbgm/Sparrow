package com.cbgm.sparrow.feature.chats.presentation.group

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.cbgm.sparrow.core.ui.error.userFacingError
import com.cbgm.sparrow.core.ui.navigation.AppRoute
import com.cbgm.sparrow.core.ui.navigation.requireRouteArgument
import com.cbgm.sparrow.core.ui.presentation.BaseViewModel
import com.cbgm.sparrow.core.util.flow.heldWhile
import com.cbgm.sparrow.core.util.logging.ChatOpenTrace
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.attachments.presentation.mapper.toMessagePart
import com.cbgm.sparrow.feature.chats.domain.model.LocationShareEvent
import com.cbgm.sparrow.feature.chats.domain.model.group.ChatMessageType
import com.cbgm.sparrow.feature.chats.domain.model.group.GroupChatContext
import com.cbgm.sparrow.feature.chats.domain.usecase.ObserveMailboxSyncUseCase
import com.cbgm.sparrow.feature.chats.domain.usecase.group.ObserveGroupChatContextUseCase
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationComposerController
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationErrors
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationHistoryController
import com.cbgm.sparrow.feature.chats.presentation.group.mapper.toGroupPinUi
import com.cbgm.sparrow.feature.chats.presentation.group.model.ExpenseSummaryLoadUi
import com.cbgm.sparrow.feature.chats.presentation.group.model.GroupConversationUiEvent
import com.cbgm.sparrow.feature.chats.presentation.group.model.GroupPinUi
import com.cbgm.sparrow.feature.expenses.domain.model.ExpenseSummary
import com.cbgm.sparrow.feature.expenses.domain.usecase.ObserveExpenseSummaryUseCase
import com.cbgm.sparrow.feature.expenses.presentation.pin.mapper.toExpensePinUi
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalIdentityNameUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveWaitingForRouteUseCase
import com.cbgm.sparrow.feature.safety.presentation.details.mapper.toMessageSafetyDetails
import com.cbgm.sparrow.feature.voice.domain.usecase.ObserveVoiceRecordingActiveUseCase
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_chats_draft_attachment_missing
import com.cbgm.sparrow.resources.feature_chats_draft_attachments_missing
import com.cbgm.sparrow.resources.feature_chats_error_contact_send_failed
import com.cbgm.sparrow.resources.feature_chats_error_group_load_failed
import com.cbgm.sparrow.resources.feature_chats_error_location_unavailable
import com.cbgm.sparrow.resources.feature_chats_share_item_skipped
import com.cbgm.sparrow.resources.feature_chats_share_items_skipped
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class GroupConversationViewModel(
    savedStateHandle: SavedStateHandle,
    observeChatContext: ObserveGroupChatContextUseCase,
    observeExpenseSummary: ObserveExpenseSummaryUseCase,
    observeMailboxSync: ObserveMailboxSyncUseCase,
    observeVoiceRecordingActive: ObserveVoiceRecordingActiveUseCase,
    getLocalIdentityName: GetLocalIdentityNameUseCase,
    private val historyController: ConversationHistoryController,
    private val composerController: ConversationComposerController,
    private val indicatorController: GroupIndicatorController,
    stateController: GroupConversationStateController,
    private val actionsController: GroupConversationActionsController,
    private val pollController: GroupPollController,
    private val pinController: GroupPinController,
    private val expenseController: GroupExpenseController,
    observeWaitingForRoute: ObserveWaitingForRouteUseCase
) : BaseViewModel() {
    private val groupId =
        savedStateHandle.requireRouteArgument<String>(AppRoute.GroupConversation::conversationId.name)
    private val targetMessageId =
        savedStateHandle.get<String>(AppRoute.GroupConversation::targetMessageId.name)
    private val logger = SparrowLog.withTag("GroupConversationViewModel")
    private val localVoterDisplayName = MutableStateFlow<String?>(null)
    private val errors = ConversationErrors("GroupConversationViewModel", viewModelScope)

    init {
        ChatOpenTrace.event("group ViewModel constructed")
        viewModelScope.launch {
            localVoterDisplayName.value = getLocalIdentityName().getOrNull()
        }
    }

    private val contextMessageId = MutableStateFlow<String?>(null)
    private val historyCursor = historyController.cursor
    private val groupContext =
        historyCursor.flatMapLatest { cursor ->
            observeChatContext(
                groupId = groupId,
                oldestCursor = cursor
            ).onStart {
                ChatOpenTrace.event("group context collection started (cursorInitial=${cursor == null})")
            }.onEach { context ->
                ChatOpenTrace.event("group context emitted messages=${context.conversation?.messages?.size ?: 0}")
                historyController.markObserved(cursor)
            }
        }

    // Share the error-aware presentation stream, so errors still become Failed.
    // All UI states, indicators and forwarding now consume the same observation.
    private val presentationContext: StateFlow<GroupContextObservation> =
        groupContext
            .map<GroupChatContext, GroupContextObservation> { context ->
                GroupContextObservation.Loaded(context)
            }.onStart { emit(GroupContextObservation.Loading) }
            .catch { error ->
                emit(
                    GroupContextObservation.Failed(
                        userFacingError("GroupConversationViewModel", error, Res.string.feature_chats_error_group_load_failed)
                    )
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = GroupContextObservation.Loading
            )

    init {
        composerController.bind(groupId, viewModelScope, ::informMissingDraftAttachments, ::informSkippedSharedItems)
        historyController.bind(viewModelScope, groupId)
        indicatorController.bind(
            scope = viewModelScope,
            groupId = groupId,
            memberContactIds = presentationContext.map { observation ->
                observation.context?.administration?.currentMemberContactIds.orEmpty()
            }
        )
        stateController.bind(
            groupId = groupId,
            scope = viewModelScope,
            presentationContext = presentationContext,
            localVoterDisplayName = localVoterDisplayName,
            contextMessageId = contextMessageId,
            errors = errors
        )
    }

    val conversationState = stateController.conversationState
    val membershipState = stateController.membershipState
    val composerState = stateController.composerState
    val contextState = stateController.contextState
    val indicatorState = stateController.indicatorState
    val historyState = stateController.historyState
    val errorMessage = stateController.errorMessage

    /** True while messages wait for a circuit through enough hops (sending directly is switched off). */
    val waitingForRoute: StateFlow<Boolean> =
        observeWaitingForRoute().stateIn(viewModelScope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L), false)

    private val expenseSummary: StateFlow<ExpenseSummaryLoadUi> =
        observeExpenseSummary(groupId)
            .map<ExpenseSummary?, ExpenseSummaryLoadUi> { summary ->
                ExpenseSummaryLoadUi.Loaded(summary?.toExpensePinUi())
            }.catch { error ->
                logger.error(error) { "Expense summary could not be observed" }
                emit(ExpenseSummaryLoadUi.Failed)
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = ExpenseSummaryLoadUi.Loading
            )

    /**
     * The pin bar. While the mailboxes are read, pins and expense boards changed while the app was closed arrive one
     * after another; they are held back, so only the newest shows instead of switching through all of them.
     */
    val pinState: StateFlow<GroupPinUi?> =
        combine(conversationState, expenseSummary) { conversation, summary ->
            conversation.toGroupPinUi(summary)
        }.heldWhile(observeMailboxSync()).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    init {
        // Context-load failures are not guaranteed to pass through setError().
        viewModelScope.launch {
            presentationContext
                .map { observation -> observation.errorMessage }
                .distinctUntilChanged()
                .collect { message ->
                    if (message != null) SparrowLog.error("GroupConversationViewModel", message)
                }
        }
        viewModelScope.launch {
            observeVoiceRecordingActive().collect { isRecording ->
                indicatorController.onLocalVoiceRecordingChanged(
                    isRecording = isRecording,
                    sendsIndicators = conversationState.value.composerState.sendsIndicators
                )
            }
        }
        actionsController.bind(
            groupId = groupId,
            scope = viewModelScope,
            conversationState = conversationState,
            composerState = composerState,
            indicatorController = indicatorController,
            errors = errors,
            lookupForwardMessage = { messageId ->
                presentationContext.first { it !is GroupContextObservation.Loading }
                    .context?.conversation?.messages?.firstOrNull {
                        it.id == messageId && it.type == ChatMessageType.USER
                    }
            }
        )
        pollController.bind(viewModelScope, groupId, actionsController, errors)
        pinController.bind(viewModelScope, groupId, errors)
        expenseController.bind(viewModelScope, groupId, errors)
        historyController.ensureTargetMessageLoaded(
            messageId = targetMessageId,
            ready = conversationState.map { !it.isLoading },
            containsMessage = { conversationState.value.messages.any { it.id == targetMessageId } },
            onError = { logger.error(it) { "Could not load target group message" } }
        )
    }

    fun onUiEvent(event: GroupConversationUiEvent) {
        when (event) {
            is GroupConversationUiEvent.MessageTextChanged -> actionsController.onMessageTextChanged(
                event.text
            )

            GroupConversationUiEvent.SendClicked -> actionsController.sendCurrentMessage()
            GroupConversationUiEvent.VoiceSendClicked -> actionsController.sendVoiceMessage()
            GroupConversationUiEvent.LoadOlderMessages -> historyController.loadOlder { logger.error(it) { "Could not load older messages" } }

            is GroupConversationUiEvent.MessageHistoryTargetRequested -> historyController.requestTarget(
                event.messageId
            ) { logger.error(it) { "History target could not be found" } }

            is GroupConversationUiEvent.ReplyToMessage -> actionsController.startReply(event.messageId)
            GroupConversationUiEvent.CancelReply -> actionsController.clearReply()
            is GroupConversationUiEvent.EditMessage -> actionsController.startEdit(event.messageId)
            is GroupConversationUiEvent.MessageContextRequested ->
                contextMessageId.value =
                    event.messageId

            GroupConversationUiEvent.MessageContextDismissed -> contextMessageId.value = null
            GroupConversationUiEvent.CancelEdit -> actionsController.cancelEdit()
            is GroupConversationUiEvent.MessageReactionSelected -> actionsController.toggleReaction(
                event.messageId,
                event.emoji
            )

            is GroupConversationUiEvent.PollVoteSubmitted ->
                pollController.vote(event.messageId, event.pollId, event.selectedOptionIds)

            is GroupConversationUiEvent.PollCloseRequested -> pollController.close(
                event.messageId,
                event.pollId
            )

            is GroupConversationUiEvent.DeleteMessage -> actionsController.deleteMessage(event.messageId)
            is GroupConversationUiEvent.PinMessage -> pinController.pin(event.messageId)
            GroupConversationUiEvent.UnpinMessage -> pinController.unpin()
            is GroupConversationUiEvent.ForwardMessage -> actionsController.forwardMessage(
                event.messageId,
                event.target
            )

            is GroupConversationUiEvent.MediaSelected -> actionsController.updateMediaSelection(
                event.media
            )

            is GroupConversationUiEvent.OpenFilePicker -> navigator.navigateTo(
                AppRoute.FilePicker(
                    event.sessionId
                )
            )

            GroupConversationUiEvent.LocationCaptureStarted -> actionsController.transitionLocationShare(
                LocationShareEvent.CAPTURE_STARTED
            )

            is GroupConversationUiEvent.ShareCurrentLocation ->
                actionsController.shareCurrentLocation(event.location.toMessagePart())

            is GroupConversationUiEvent.LocationCaptureFailed -> {
                actionsController.transitionLocationShare(LocationShareEvent.FAILED)
                SparrowLog.error("GroupConversationViewModel", "Location capture failed: ${event.message}")
                errors.report(Res.string.feature_chats_error_location_unavailable)
            }

            is GroupConversationUiEvent.ShareContact ->
                actionsController.sendAttachmentOnly(
                    part = event.contact.toMessagePart(),
                    fallbackError = Res.string.feature_chats_error_contact_send_failed
                )

            is GroupConversationUiEvent.AddSharedContact -> actionsController.addSharedContact(event.contact)
            is GroupConversationUiEvent.AttachmentError -> errors.report(event.text)
            GroupConversationUiEvent.HeaderClicked -> navigator.navigateTo(
                AppRoute.GroupDetails(
                    groupId
                )
            )

            GroupConversationUiEvent.SearchClicked -> navigator.navigateTo(
                AppRoute.MessageSearch(
                    conversationId = groupId
                )
            )

            GroupConversationUiEvent.CreatePollClicked -> navigator.navigateTo(AppRoute.CreatePoll(groupId))
            is GroupConversationUiEvent.ActivateExpensesClicked ->
                expenseController.activateBoard(event.currencyCode)
            GroupConversationUiEvent.CloseExpensesClicked -> expenseController.closeBoard()
            GroupConversationUiEvent.ExpenseOverviewClicked -> navigator.navigateTo(AppRoute.ExpenseOverview(groupId))
            GroupConversationUiEvent.AddExpenseClicked -> navigator.navigateTo(
                AppRoute.CreateExpense(
                    groupId
                )
            )

            is GroupConversationUiEvent.RetryMessage -> actionsController.retryFailedMessage(event.messageId)
            is GroupConversationUiEvent.SafetyWarningClicked ->
                navigator.navigateTo(
                    event.warning.toMessageSafetyDetails(
                        event.messageId,
                        event.contactId
                    )
                )

            GroupConversationUiEvent.BackClicked -> navigateBack()
        }
    }

    /** Opened at a message (from search or a link): back to where that came from, otherwise to the chat list. */
    private fun navigateBack() {
        if (targetMessageId != null) {
            navigator.popBackStack()
        } else {
            navigator.popBackStackTo(AppRoute.Main)
        }
    }

    fun stopIndicator() = indicatorController.stopLocalIndicator()

    fun markConversationRead() = actionsController.markConversationRead()

    private fun informMissingDraftAttachments(count: Int) {
        if (count == 1) {
            errors.inform(Res.string.feature_chats_draft_attachment_missing)
        } else {
            errors.inform(Res.string.feature_chats_draft_attachments_missing, count)
        }
    }

    private fun informSkippedSharedItems(count: Int) {
        if (count == 1) {
            errors.inform(Res.string.feature_chats_share_item_skipped)
        } else {
            errors.inform(Res.string.feature_chats_share_items_skipped, count)
        }
    }

    /** The app goes to the background: the draft is saved at once, the process may end. */
    fun saveDraft() = composerController.saveNow()

    override fun onCleared() {
        composerController.leave()
    }
}
