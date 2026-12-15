package com.cbgm.sparrow.feature.avatar.domain.model

data class GroupAvatarMetadata(
    val groupId: String,
    val changedAtEpochMilliseconds: Long = 0L,
    val hasAvatar: Boolean = false
)
