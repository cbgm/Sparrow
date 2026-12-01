package com.cbgm.sparrow.protocol.attachment

import com.cbgm.sparrow.core.base.messagepart.data.model.MessagePartDto

interface GroupPinnedAttachmentSource {
    /** Whether [attachmentId] belongs to the message pinned in group [groupId], so its bytes may be loaded for it. */
    suspend fun isPinned(
        groupId: String,
        attachmentId: String
    ): Boolean

    /**
     * The part [attachmentId] as the pin of group [groupId] carries it (with its blob reference), for a member who never
     * received the pinned message; null when the pin holds no such part.
     */
    suspend fun pinnedPart(
        groupId: String,
        attachmentId: String
    ): MessagePartDto?
}
