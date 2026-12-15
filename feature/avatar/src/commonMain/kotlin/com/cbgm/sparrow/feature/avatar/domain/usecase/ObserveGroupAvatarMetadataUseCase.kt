package com.cbgm.sparrow.feature.avatar.domain.usecase

import com.cbgm.sparrow.feature.avatar.domain.model.GroupAvatarMetadata
import com.cbgm.sparrow.feature.avatar.domain.repository.GroupAvatarRepository
import kotlinx.coroutines.flow.Flow

/** Whether a group has an avatar and when it changed, without the image. */
class ObserveGroupAvatarMetadataUseCase(
    private val repository: GroupAvatarRepository
) {
    operator fun invoke(groupId: String): Flow<GroupAvatarMetadata> = repository.observeMetadata(groupId)
}
