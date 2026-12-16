package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model

/** A pin of group [groupId] whose pinned message [messageId] is stored without some of its content. */
data class IncompleteGroupPin(
    val groupId: String,
    val messageId: String
)
