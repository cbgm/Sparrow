package com.cbgm.sparrow.feature.chats.domain.model.notes

import com.cbgm.sparrow.feature.chats.domain.model.direct.DirectMessage

/**
 * The chat with yourself. Its notes are own messages that were never sent; they are kept as [DirectMessage]s without
 * a contact, so they show like any own message.
 */
data class NotesChat(
    val id: String,
    val notes: List<DirectMessage>
)
