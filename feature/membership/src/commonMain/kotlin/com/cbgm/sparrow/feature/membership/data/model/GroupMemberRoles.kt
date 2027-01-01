package com.cbgm.sparrow.feature.membership.data.model

internal const val GROUP_OWNER_ROLE = "OWNER"
internal const val GROUP_ADMIN_ROLE = "ADMIN"
internal const val GROUP_MEMBER_ROLE = "MEMBER"
internal const val GROUP_LEFT_ROLE = "LEFT"

internal fun String.isGroupAdminRole(): Boolean =
    this == GROUP_OWNER_ROLE || this == GROUP_ADMIN_ROLE
