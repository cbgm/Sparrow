package com.cbgm.sparrow.feature.notification.device

import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.feature.notification.domain.model.ConversationNotification
import com.cbgm.sparrow.feature.notification.presentation.ConversationNotificationPresenter
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.base_app_name
import com.cbgm.sparrow.resources.feature_notification_new_message
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/**
 * Message notifications on iOS, one per conversation. Without push, iOS shows them only while Sparrow still runs (in the
 * foreground, or shortly after it went to the background).
 */
class IosConversationNotificationPresenter(
    private val applicationScope: ApplicationCoroutineScope
) : ConversationNotificationPresenter {
    override fun show(notification: ConversationNotification) {
        applicationScope.launch {
            showLocalNotification(
                identifier = identifier(notification.conversationId),
                title = notification.title.takeIf(String::isNotBlank) ?: getString(Res.string.base_app_name),
                body = notification.messagePreview ?: getString(Res.string.feature_notification_new_message)
            )
        }
    }

    override fun cancel(conversationId: String) {
        cancelLocalNotification(identifier(conversationId))
    }

    private fun identifier(conversationId: String): String = "conversation.$conversationId"
}
