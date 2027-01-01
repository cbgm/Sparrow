package com.cbgm.sparrow.feature.membership.data.model

internal enum class GroupConversationStateDto {
    READY,
    JOINING,
    WAITING_FOR_MEMBERS,
    DISTRIBUTING_KEYS,
    LEAVING,
    REMOVED,
    DELETED,
    FAILED
}

internal sealed interface GroupLeaveRequirementDto {
    data object CanLeave : GroupLeaveRequirementDto

    data class PromoteAdminFirst(
        val contactIds: Set<String>
    ) : GroupLeaveRequirementDto
}

internal data class GroupMemberProgressDto(
    val contactId: String,
    val status: GroupMemberProgressStatusDto
)

internal enum class GroupMemberProgressStatusDto {
    PENDING,
    JOINING,
    KEY_EXCHANGE,
    ACTIVE,
    FAILED
}
