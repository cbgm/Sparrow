package com.cbgm.sparrow.feature.avatar.domain.usecase

import com.cbgm.sparrow.feature.avatar.domain.repository.GroupAvatarRepository

/** Groups whose avatar was saved locally but not queued for the members yet. */
class FindPublishPendingGroupAvatarsUseCase(
    private val repository: GroupAvatarRepository
) {
    suspend operator fun invoke(): Result<List<String>> = repository.findPublishPendingGroupIds()
}
