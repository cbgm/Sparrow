package com.cbgm.sparrow.feature.avatar.domain.usecase

import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatar
import com.cbgm.sparrow.feature.avatar.domain.repository.GroupAvatarRepository
import kotlinx.coroutines.flow.Flow

/** A group's avatar as it changes. */
class ObserveGroupAvatarUseCase(
    private val repository: GroupAvatarRepository
) {
    operator fun invoke(groupId: String): Flow<GroupAvatar> = repository.observe(groupId)
}
