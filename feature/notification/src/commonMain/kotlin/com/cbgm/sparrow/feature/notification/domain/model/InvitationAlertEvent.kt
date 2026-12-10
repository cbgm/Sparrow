package com.cbgm.sparrow.feature.notification.domain.model

/** An invitation someone sent this user, to announce or to take back once it is answered. */
sealed interface InvitationAlertEvent {
    data class Show(
        val invitationId: String,
        val senderName: String?
    ) : InvitationAlertEvent

    data class Cancel(
        val invitationId: String
    ) : InvitationAlertEvent
}
