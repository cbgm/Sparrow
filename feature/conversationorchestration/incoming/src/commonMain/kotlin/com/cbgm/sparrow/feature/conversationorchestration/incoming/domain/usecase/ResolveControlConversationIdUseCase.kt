package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindDirectConversationIdUseCase

/**
 * The conversation identity and invitation packets are handled in: the contact's chat, or an ID derived from the
 * packet when there is none yet. No chat is created for them.
 */
class ResolveControlConversationIdUseCase(
    private val findDirectConversationId: FindDirectConversationIdUseCase
) {
    suspend operator fun invoke(contactId: String, packetId: String): Result<String> =
        safeSuspendCall(logFailure = false) {
            findDirectConversationId(contactId).getOrThrow() ?: "control-$packetId"
        }
}
