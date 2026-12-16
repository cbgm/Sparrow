package com.cbgm.sparrow.feature.notification.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.chats.domain.model.overview.ConversationOverviewType
import com.cbgm.sparrow.feature.chats.domain.usecase.overview.ObserveConversationOverviewsUseCase
import com.cbgm.sparrow.feature.notification.domain.model.NotificationConversationTarget
import kotlinx.coroutines.flow.first

class ResolveNotificationConversationUseCase(
    private val observeConversationOverviews: ObserveConversationOverviewsUseCase
) {
    suspend operator fun invoke(conversationId: String): Result<NotificationConversationTarget?> =
        safeSuspendCall(logFailure = false) {
            val conversation =
                observeConversationOverviews()
                    .first()
                    .firstOrNull { conversation ->
                        conversation.id == conversationId
                    } ?: return@safeSuspendCall null

            if (conversation.type == ConversationOverviewType.GROUP) {
                NotificationConversationTarget.Group(conversationId = conversation.id)
            } else {
                NotificationConversationTarget.Direct(
                    conversationId = conversation.id,
                    contactId = conversation.contactId,
                    contactName = conversation.displayName
                )
            }
        }
}
