package com.cbgm.sparrow.feature.conversationorchestration.message.domain.model

/**
 * Where a group poll is stored on this device: in its message, or only in the group's pinned message when the message
 * itself never reached this device (a member who joined after the poll was pinned).
 */
sealed interface PollHolder {
    val groupId: String
    val messageId: String

    /** Whether the local user created the poll. */
    val isMine: Boolean

    /** Who created the poll; null for the local user or when the creator is unknown. */
    val senderContactId: String?

    data class Message(
        val message: StoredMessage
    ) : PollHolder {
        override val groupId: String get() = message.conversationId
        override val messageId: String get() = message.id
        override val isMine: Boolean get() = message.isMine
        override val senderContactId: String? get() = message.senderContactId
    }

    data class Pin(
        override val groupId: String,
        override val messageId: String,
        override val isMine: Boolean,
        override val senderContactId: String?
    ) : PollHolder
}
