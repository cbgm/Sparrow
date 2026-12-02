package com.cbgm.sparrow.protocol.attachment

import com.cbgm.sparrow.core.base.messagepart.domain.model.Contact

/** The contact card a message part holds, for a module that must carry it along without the part's blob. */
interface MessageContactSource {
    /** The card of contact part [partId] with name and number, or null when it cannot be read. */
    suspend fun contact(partId: String): Contact?
}
