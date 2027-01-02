package com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.mapper

import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.dto.GroupDescriptionDto
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.dto.GroupTitleDto
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupDescriptionState
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupTitleState

internal fun GroupTitleDto.toGroupTitleState(groupId: String): GroupTitleState =
    GroupTitleState(
        groupId = groupId,
        title = title,
        changedAtEpochMilliseconds = changedAtEpochMilliseconds,
        publishPending = publishPending
    )

internal fun GroupTitleState.toGroupTitleDto(): GroupTitleDto =
    GroupTitleDto(
        title = title,
        changedAtEpochMilliseconds = changedAtEpochMilliseconds,
        publishPending = publishPending
    )

internal fun GroupDescriptionDto.toGroupDescriptionState(groupId: String): GroupDescriptionState =
    GroupDescriptionState(
        groupId = groupId,
        description = description,
        changedAtEpochMilliseconds = changedAtEpochMilliseconds,
        publishPending = publishPending
    )

internal fun GroupDescriptionState.toGroupDescriptionDto(): GroupDescriptionDto =
    GroupDescriptionDto(
        description = description,
        changedAtEpochMilliseconds = changedAtEpochMilliseconds,
        publishPending = publishPending
    )
