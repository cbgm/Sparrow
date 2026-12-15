package com.cbgm.sparrow.feature.attachments.domain.usecase

import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository

/** The messages that hold the expenses of a board. */
class FindExpenseMessageIdsUseCase(
    private val repository: MessageAttachmentOperationsRepository
) {
    suspend operator fun invoke(conversationId: String, boardId: String): Result<List<String>> =
        repository.findExpenseMessageIds(conversationId, boardId)
}
