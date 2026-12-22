package com.cbgm.sparrow.feature.chats.presentation.common.history.model

import com.cbgm.sparrow.core.base.message.domain.model.MessageContentStatus
import com.cbgm.sparrow.core.base.message.domain.model.MessageDeliveryStatus
import com.cbgm.sparrow.core.base.messagepart.ui.model.MessagePartUi
import com.cbgm.sparrow.feature.chats.domain.model.MessageSecurity
import com.cbgm.sparrow.feature.chats.domain.model.group.ChatMessageType
import com.cbgm.sparrow.feature.chats.presentation.group.model.GroupMessageUi
import com.cbgm.sparrow.feature.safety.presentation.details.model.MessageSafetyWarningUi

data class MessageBubbleUi(
    val id: String,
    val isMine: Boolean,
    val security: MessageSecurity,
    val contentStatus: MessageContentStatus,
    val deliveryStatus: MessageDeliveryStatus,
    /** When it was written, as a time of day. */
    val time: String = "",
    /** When it was written, in epoch milliseconds. */
    val writtenAt: Long = 0L,
    /** Anything but [ChatMessageType.USER] is a line in the history, not a bubble. */
    val type: ChatMessageType = ChatMessageType.USER,
    val groupExtension: GroupMessageUi? = null,
    /** A contact's changed number that its phone book entry does not have yet: the line offers to add it there. */
    val offersPhoneBookUpdate: Boolean = false,
    val canEdit: Boolean = false,
    val senderName: String? = null,
    val senderIsInContacts: Boolean = true,
    val deliveryProgress: DeliveryProgressUi = DeliveryProgressUi(),
    val safetyWarning: MessageSafetyWarningUi? = null,
    val reply: MessageReplyUi? = null,
    val reactions: List<MessageReactionUi> = emptyList(),
    val parts: List<MessagePartUi> = emptyList()
)

data class DeliveryProgressUi(
    val recipientCount: Int = 0,
    val deliveredCount: Int = 0,
    val readCount: Int = 0
)

data class MessageReplyUi(
    val messageId: String,
    val isMine: Boolean? = null,
    val senderName: String? = null,
    val previewText: String? = null
)

data class MessageReactionUi(
    val emoji: String,
    val count: Int,
    val reactedByMe: Boolean
)
