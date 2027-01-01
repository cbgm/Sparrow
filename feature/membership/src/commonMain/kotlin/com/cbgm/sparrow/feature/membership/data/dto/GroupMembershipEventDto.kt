package com.cbgm.sparrow.feature.membership.data.dto

internal enum class GroupMembershipEventDto {
    JOIN_REQUESTED,
    JOIN_SEND_FAILED,
    IDENTITY_CONFIRMED,
    WELCOME_SENT,
    WELCOME_RECEIVED,
    MEMBER_READY,
    MEMBER_ACTIVATED,
    LEAVE_REQUESTED,
    REMOVE,
    GROUP_DELETED
}
