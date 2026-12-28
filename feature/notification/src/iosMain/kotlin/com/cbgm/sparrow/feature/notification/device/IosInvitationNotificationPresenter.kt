package com.cbgm.sparrow.feature.notification.device

import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.feature.notification.presentation.InvitationNotificationPresenter
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_notification_invitation_text
import com.cbgm.sparrow.resources.feature_notification_invitation_text_unknown
import com.cbgm.sparrow.resources.feature_notification_invitation_title
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/** Invitation notifications on iOS, one per invitation. */
class IosInvitationNotificationPresenter(
    private val applicationScope: ApplicationCoroutineScope
) : InvitationNotificationPresenter {
    override fun show(invitationId: String, senderName: String?) {
        applicationScope.launch {
            showLocalNotification(
                identifier = identifier(invitationId),
                title = getString(Res.string.feature_notification_invitation_title),
                body = senderName?.let { name -> getString(Res.string.feature_notification_invitation_text, name) }
                    ?: getString(Res.string.feature_notification_invitation_text_unknown)
            )
        }
    }

    override fun cancel(invitationId: String) {
        cancelLocalNotification(identifier(invitationId))
    }

    private fun identifier(invitationId: String): String = "invitation.$invitationId"
}
