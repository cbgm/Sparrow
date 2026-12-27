package com.cbgm.sparrow.feature.chats.domain.model.direct

import com.cbgm.sparrow.core.base.message.domain.model.MessageContentStatus
import com.cbgm.sparrow.core.base.message.domain.model.MessageDeliveryStatus
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.feature.chats.domain.model.MessageReaction
import com.cbgm.sparrow.feature.chats.domain.model.MessageSecurity
import com.cbgm.sparrow.feature.chats.domain.model.group.ChatMessageType

data class DirectMessage(
    val id: String,
    val contactId: String,
    val isMine: Boolean,
    val timestamp: Long,
    val security: MessageSecurity,
    val contentStatus: MessageContentStatus,
    val deliveryStatus: MessageDeliveryStatus,
    val replyToMessageId: String? = null,
    val type: ChatMessageType = ChatMessageType.USER,
    val reactions: List<MessageReaction> = emptyList(),
    val parts: List<MessagePart> = emptyList()
)
