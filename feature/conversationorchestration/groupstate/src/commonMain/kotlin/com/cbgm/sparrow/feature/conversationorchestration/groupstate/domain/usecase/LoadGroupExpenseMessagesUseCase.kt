package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.attachments.domain.usecase.FindExpenseMessageIdsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.GetMessagePartsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupExpenseMessage
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.StoredMessage
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.GetGroupMessageTextUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.GetGroupMessageUseCase

/** All stored messages of an expense board in send order, so a new member can replay the board's history. */
class LoadGroupExpenseMessagesUseCase(
    private val findExpenseMessageIds: FindExpenseMessageIdsUseCase,
    private val getMessageParts: GetMessagePartsUseCase,
    private val getGroupMessage: GetGroupMessageUseCase,
    private val getGroupMessageText: GetGroupMessageTextUseCase
) {
    suspend operator fun invoke(groupId: String, boardId: String): Result<List<GroupExpenseMessage>> =
        safeSuspendCall(logFailure = false) {
            findExpenseMessageIds(groupId, boardId).getOrThrow()
                .mapNotNull { messageId -> getGroupMessage(messageId).getOrThrow() }
                .sortedBy(StoredMessage::createdAtEpochMilliseconds)
                .map { message ->
                    GroupExpenseMessage(
                        message = message,
                        text = getGroupMessageText(message.id).getOrThrow().orEmpty(),
                        parts = getMessageParts(message.id).getOrThrow()
                    )
                }
        }
}
