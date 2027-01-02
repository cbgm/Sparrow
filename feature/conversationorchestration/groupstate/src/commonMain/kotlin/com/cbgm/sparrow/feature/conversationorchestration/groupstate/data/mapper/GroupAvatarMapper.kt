package com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.mapper

import com.cbgm.sparrow.core.packet.avatar.GroupAvatarMetadata
import com.cbgm.sparrow.core.packet.avatar.GroupAvatarPayload
import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatarState

internal fun GroupAvatarState.toGroupAvatarMetadata(): GroupAvatarMetadata =
    GroupAvatarMetadata(
        changedAtEpochMilliseconds = changedAtEpochMilliseconds,
        hasAvatar = bytes != null,
        payload = bytes?.let { GroupAvatarPayload(it.copyOf()) }
    )
