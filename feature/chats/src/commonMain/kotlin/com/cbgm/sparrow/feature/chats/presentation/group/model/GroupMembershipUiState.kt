package com.cbgm.sparrow.feature.chats.presentation.group.model

import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberProgressStatus

data class GroupMemberProgressUi(
    /** Null for a member without a known name. */
    val displayName: String?,
    val status: GroupMemberProgressStatus
)

data class GroupMembershipUiState(
    val memberCount: Int = 0,
    val readyMemberCount: Int = 0,
    val pendingMemberCount: Int = 0,
    val memberProgress: List<GroupMemberProgressUi> = emptyList()
)
