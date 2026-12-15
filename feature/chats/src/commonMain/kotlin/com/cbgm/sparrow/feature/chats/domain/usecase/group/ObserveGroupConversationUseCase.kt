package com.cbgm.sparrow.feature.chats.domain.usecase.group

import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveMessageAttachmentPartsUseCase
import com.cbgm.sparrow.feature.chats.domain.model.group.GroupConversation
import com.cbgm.sparrow.feature.chats.domain.repository.group.GroupConversationReadRepository
import com.cbgm.sparrow.feature.membership.domain.usecase.ObserveGroupConversationMembershipUseCase
import kotlinx.coroutines.flow.Flow

class ObserveGroupConversationUseCase(
    private val repository: GroupConversationReadRepository,
    private val observeMessageAttachmentParts: ObserveMessageAttachmentPartsUseCase,
    private val observeGroupConversationMembership: ObserveGroupConversationMembershipUseCase
) {
    operator fun invoke(groupId: String): Flow<GroupConversation?> = repository.observe(groupId, observeMessageAttachmentParts::invoke, observeGroupConversationMembership(groupId))
}
