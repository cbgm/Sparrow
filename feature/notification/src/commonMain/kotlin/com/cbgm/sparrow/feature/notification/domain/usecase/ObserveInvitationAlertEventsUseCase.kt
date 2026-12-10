package com.cbgm.sparrow.feature.notification.domain.usecase

import com.cbgm.sparrow.feature.invite.domain.model.Invitation
import com.cbgm.sparrow.feature.invite.domain.model.InvitationDirection
import com.cbgm.sparrow.feature.invite.domain.model.InvitationStatus
import com.cbgm.sparrow.feature.invite.domain.usecase.ObserveInvitationsUseCase
import com.cbgm.sparrow.feature.notification.domain.model.InvitationAlertEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Announces each incoming invitation that arrives while Sparrow runs, and takes the announcement back once it is no
 * longer pending. Invitations already there when observing starts are not announced again.
 */
class ObserveInvitationAlertEventsUseCase(
    private val observeInvitations: ObserveInvitationsUseCase
) {
    operator fun invoke(): Flow<InvitationAlertEvent> =
        flow {
            var pending: Map<String, Invitation>? = null
            observeInvitations(InvitationDirection.INCOMING).collect { invitations ->
                val next = invitations.filter { it.status == InvitationStatus.PENDING }.associateBy { it.invitationId }
                val previous = pending
                pending = next
                if (previous == null) return@collect

                (previous.keys - next.keys).forEach { invitationId -> emit(InvitationAlertEvent.Cancel(invitationId)) }
                next.values
                    .filter { invitation -> invitation.invitationId !in previous }
                    .forEach { invitation ->
                        emit(InvitationAlertEvent.Show(invitation.invitationId, invitation.senderName()))
                    }
            }
        }

    private fun Invitation.senderName(): String? =
        listOf(phoneContactName, peerDisplayName, peerSecondaryText).firstOrNull { !it.isNullOrBlank() }
}
