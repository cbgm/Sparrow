package com.cbgm.sparrow.feature.chats.presentation.forwarding.model

import com.cbgm.sparrow.feature.avatar.domain.model.AvatarTarget
import com.cbgm.sparrow.feature.conversationorchestration.api.command.ForwardTarget

data class ForwardingTargetUi(
    val id: String,
    val displayName: String,
    /** Null for the notes chat, which shows a bookmark. */
    val avatarTarget: AvatarTarget?,
    val target: ForwardTarget,
    val isNotes: Boolean = false
)
