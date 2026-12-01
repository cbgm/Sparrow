package com.cbgm.sparrow.feature.chats.presentation.common.controller

import com.cbgm.sparrow.feature.conversationorchestration.api.model.ConversationFailureException
import com.cbgm.sparrow.feature.conversationorchestration.api.model.ConversationFailureReason
import com.cbgm.sparrow.feature.transport.domain.rule.isFileTransferFailure
import com.cbgm.sparrow.feature.transport.domain.rule.isWaitingForRoute
import com.cbgm.sparrow.resources.Res
import com.cbgm.sparrow.resources.feature_chats_error_contact_blocked
import com.cbgm.sparrow.resources.feature_chats_error_needs_acceptance
import com.cbgm.sparrow.resources.feature_chats_error_not_allowed
import com.cbgm.sparrow.resources.feature_chats_error_upload_waiting
import com.cbgm.sparrow.resources.feature_chats_error_waiting_for_route
import org.jetbrains.compose.resources.StringResource

/** What the user reads when a conversation action failed: what happened, never the technical failure. */
internal fun Throwable.failureText(fallback: StringResource): StringResource =
    when {
        isWaitingForRoute() -> Res.string.feature_chats_error_waiting_for_route
        isFileTransferFailure() -> Res.string.feature_chats_error_upload_waiting
        this is ConversationFailureException -> failure.reason.text() ?: fallback
        else -> fallback
    }

internal fun ConversationFailureReason.text(): StringResource? =
    when (this) {
        ConversationFailureReason.AUTHORIZATION_REQUIRED -> Res.string.feature_chats_error_needs_acceptance
        ConversationFailureReason.CONTACT_BLOCKED -> Res.string.feature_chats_error_contact_blocked
        ConversationFailureReason.NOT_ALLOWED -> Res.string.feature_chats_error_not_allowed
        ConversationFailureReason.INVALID_INPUT, ConversationFailureReason.UNEXPECTED -> null
    }
