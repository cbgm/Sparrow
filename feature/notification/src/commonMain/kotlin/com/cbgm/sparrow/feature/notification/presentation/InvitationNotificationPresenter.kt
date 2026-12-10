package com.cbgm.sparrow.feature.notification.presentation

interface InvitationNotificationPresenter {
    fun show(invitationId: String, senderName: String?)

    fun cancel(invitationId: String)
}
