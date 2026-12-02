package com.cbgm.sparrow.protocol.attachment

import com.cbgm.sparrow.core.base.messagepart.data.model.MessagePartDto
import com.cbgm.sparrow.core.base.messagepart.domain.model.Contact
import com.cbgm.sparrow.core.base.messagepart.domain.model.Location

/**
 * The content of a contact or location part, for a module that must carry it along without the part's blob (a pinned
 * message's snapshot for a member who never received the message).
 */
interface MessagePartContentSource {
    /** The card of contact part [partId] with name and number, or null when it cannot be read. */
    suspend fun contact(partId: String): Contact?

    /** Location part [partId] with its coordinates, or null when it cannot be read. */
    suspend fun location(partId: String): Location?

    /** The stored parts of message [messageId] with their blob references; empty when the message is unknown. */
    suspend fun parts(messageId: String): List<MessagePartDto>
}
