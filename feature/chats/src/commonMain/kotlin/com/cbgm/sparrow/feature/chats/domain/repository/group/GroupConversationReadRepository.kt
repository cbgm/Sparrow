package com.cbgm.sparrow.feature.chats.domain.repository.group

import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.feature.chats.domain.model.MessageHistoryCursor
import com.cbgm.sparrow.feature.chats.domain.model.group.GroupConversation
import com.cbgm.sparrow.feature.membership.domain.model.GroupConversationMembershipSnapshot
import kotlinx.coroutines.flow.Flow

interface GroupConversationReadRepository {
    /**
     * [attachmentParts] loads the attachment parts of the visible messages (attachments owns them), [membership] is the
     * group's members and their lifecycle (membership owns them).
     */
    fun observe(
        groupId: String,
        attachmentParts: (messageIds: List<String>) -> Flow<Map<String, List<MessagePart>>>,
        membership: Flow<GroupConversationMembershipSnapshot>,
        oldestCursor: MessageHistoryCursor? = null
    ): Flow<GroupConversation?>
}
