package com.cbgm.sparrow.feature.chats.data.dto

import com.cbgm.sparrow.data.database.entity.MessageEntity
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberLifecycleSnapshot

internal data class GroupLocalMembershipTimelineDto(
    val visibleMessages: List<MessageEntity>,
    val currentMemberships: List<GroupMemberLifecycleSnapshot>,
    val isLocallyInactive: Boolean
)
