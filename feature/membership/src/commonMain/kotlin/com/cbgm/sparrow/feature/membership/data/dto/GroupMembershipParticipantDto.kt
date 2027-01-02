package com.cbgm.sparrow.feature.membership.data.dto

internal data class GroupMembershipParticipantDto(
    val contactId: String,
    val role: String,
    val joinedAtEpochMilliseconds: Long
)
