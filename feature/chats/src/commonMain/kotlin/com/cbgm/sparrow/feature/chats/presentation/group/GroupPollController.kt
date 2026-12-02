package com.cbgm.sparrow.feature.chats.presentation.group

import com.cbgm.sparrow.core.base.messagepart.domain.model.Poll
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationErrors
import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationMediaController
import com.cbgm.sparrow.feature.conversationorchestration.api.ConversationOrchestrator
import com.cbgm.sparrow.feature.conversationorchestration.api.awaitResult
import com.cbgm.sparrow.feature.conversationorchestration.api.command.GroupMessageCommand
import com.cbgm.sparrow.feature.polls.domain.usecase.ClearFinishedPollUseCase
import com.cbgm.sparrow.feature.polls.domain.usecase.ObserveFinishedPollUseCase
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_chats_error_poll_clear_failed
import com.cbgm.sparrow.resources.feature_chats_error_poll_close_failed
import com.cbgm.sparrow.resources.feature_chats_error_poll_send_failed
import com.cbgm.sparrow.resources.feature_chats_error_poll_vote_failed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class GroupPollController(
    private val orchestrator: ConversationOrchestrator,
    private val observeFinishedPoll: ObserveFinishedPollUseCase,
    private val clearFinishedPoll: ClearFinishedPollUseCase,
    private val media: ConversationMediaController
) {
    private lateinit var scope: CoroutineScope
    private lateinit var errors: ConversationErrors
    private lateinit var actions: GroupConversationActionsController
    private lateinit var groupId: String

    internal fun bind(
        scope: CoroutineScope,
        groupId: String,
        actions: GroupConversationActionsController,
        errors: ConversationErrors
    ) {
        this.scope = scope
        this.groupId = groupId
        this.actions = actions
        this.errors = errors
        scope.launch { observeFinishedPoll().collect { sendFinishedPoll(it) } }
    }

    fun vote(messageId: String, pollId: String, selectedOptionIds: Set<String>) {
        scope.launch {
            orchestrator.awaitResult(GroupMessageCommand.VotePoll(groupId, messageId, pollId, selectedOptionIds))
                .onFailure { errors.report(Res.string.feature_chats_error_poll_vote_failed, it) }
        }
    }

    fun close(messageId: String, pollId: String) {
        scope.launch {
            orchestrator.awaitResult(GroupMessageCommand.ClosePoll(groupId, messageId, pollId))
                .onFailure { errors.report(Res.string.feature_chats_error_poll_close_failed, it) }
        }
    }

    private fun sendFinishedPoll(poll: Poll) {
        actions.sendAttachmentOnly(poll, Res.string.feature_chats_error_poll_send_failed) {
            media.deleteLocalPaths(
                poll.images.flatMap { listOfNotNull(it.localFilePath, it.thumbnailFilePath) }
            )
            clearFinishedPoll().onFailure {
                errors.report(Res.string.feature_chats_error_poll_clear_failed, it)
            }
        }
    }
}
