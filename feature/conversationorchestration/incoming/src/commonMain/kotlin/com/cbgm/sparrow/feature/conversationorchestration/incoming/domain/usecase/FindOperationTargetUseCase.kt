package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.usecase

import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.model.OperationConversation
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.StoredMessage
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.GetDirectMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.GetGroupMessageUseCase

/** Loads the message an incoming operation refers to. */
class FindOperationTargetUseCase(
    private val getDirectMessage: GetDirectMessageUseCase,
    private val getGroupMessage: GetGroupMessageUseCase
) {
    suspend operator fun invoke(conversation: OperationConversation, messageId: String): Result<StoredMessage?> =
        when (conversation) {
            OperationConversation.DIRECT -> getDirectMessage(messageId)
            OperationConversation.GROUP -> getGroupMessage(messageId)
        }
}
