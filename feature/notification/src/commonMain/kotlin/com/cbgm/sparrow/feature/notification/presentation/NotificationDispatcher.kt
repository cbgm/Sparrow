package com.cbgm.sparrow.feature.notification.presentation

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.notification.domain.model.ConversationNotificationEvent
import com.cbgm.sparrow.feature.notification.domain.model.InvitationAlertEvent
import com.cbgm.sparrow.feature.notification.domain.usecase.ObserveConversationNotificationEventsUseCase
import com.cbgm.sparrow.feature.notification.domain.usecase.ObserveInvitationAlertEventsUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Turns new messages and incoming invitations into system notifications for as long as Sparrow runs. */
class NotificationDispatcher(
    private val observeConversationNotificationEvents: ObserveConversationNotificationEventsUseCase,
    private val observeInvitationAlertEvents: ObserveInvitationAlertEventsUseCase,
    private val conversationPresenter: ConversationNotificationPresenter,
    private val invitationPresenter: InvitationNotificationPresenter
) {
    private val logger = SparrowLog.withTag("NotificationDispatcher")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var conversationJob: Job? = null
    private var invitationJob: Job? = null

    fun start() {
        if (conversationJob?.isActive != true) conversationJob = observeConversations()
        if (invitationJob?.isActive != true) invitationJob = observeInvitations()
    }

    private fun observeConversations(): Job =
        scope
            .launch {
                observeConversationNotificationEvents().collect { event ->
                    when (event) {
                        is ConversationNotificationEvent.Show -> conversationPresenter.show(event.notification)
                        is ConversationNotificationEvent.Cancel -> conversationPresenter.cancel(event.conversationId)
                    }
                }
            }.also { job -> job.logStop("Conversation notification observation stopped") }

    private fun observeInvitations(): Job =
        scope
            .launch {
                observeInvitationAlertEvents().collect { event ->
                    when (event) {
                        is InvitationAlertEvent.Show -> invitationPresenter.show(event.invitationId, event.senderName)
                        is InvitationAlertEvent.Cancel -> invitationPresenter.cancel(event.invitationId)
                    }
                }
            }.also { job -> job.logStop("Invitation notification observation stopped") }

    private fun Job.logStop(message: String) {
        invokeOnCompletion { error ->
            if (error != null) logger.error(error) { message }
        }
    }
}
