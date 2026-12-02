package com.cbgm.sparrow.feature.chats.presentation.group

import com.cbgm.sparrow.feature.chats.presentation.common.controller.ConversationErrors
import com.cbgm.sparrow.feature.chats.presentation.common.controller.failureText
import com.cbgm.sparrow.feature.conversationorchestration.api.ConversationOrchestrator
import com.cbgm.sparrow.feature.conversationorchestration.api.awaitResult
import com.cbgm.sparrow.feature.conversationorchestration.api.command.GroupMessageCommand
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_chats_error_pin_failed
import com.cbgm.sparrow.resources.feature_chats_error_unpin_failed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

class GroupPinController(
    private val orchestrator: ConversationOrchestrator
) {
    private lateinit var scope: CoroutineScope
    private lateinit var errors: ConversationErrors
    private lateinit var groupId: String

    internal fun bind(scope: CoroutineScope, groupId: String, errors: ConversationErrors) {
        this.scope = scope
        this.groupId = groupId
        this.errors = errors
    }

    fun pin(messageId: String) = execute(Res.string.feature_chats_error_pin_failed) {
        orchestrator.awaitResult(GroupMessageCommand.PinMessage(groupId, messageId))
    }

    fun unpin() = execute(Res.string.feature_chats_error_unpin_failed) {
        orchestrator.awaitResult(GroupMessageCommand.UnpinMessage(groupId))
    }

    private fun execute(fallback: StringResource, action: suspend () -> Result<*>) {
        scope.launch { action().onFailure { errors.report(it.failureText(fallback), it) } }
    }
}
