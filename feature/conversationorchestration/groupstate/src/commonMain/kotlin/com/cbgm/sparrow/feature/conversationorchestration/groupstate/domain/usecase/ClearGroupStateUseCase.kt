package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.avatar.domain.usecase.DeleteLocalGroupAvatarUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupDescriptionRepository
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupPinRepository
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupTitleRepository

/** Removes the locally stored title, description, avatar and pin of a deleted group. */
class ClearGroupStateUseCase(
    private val titleRepository: GroupTitleRepository,
    private val descriptionRepository: GroupDescriptionRepository,
    private val deleteLocalGroupAvatar: DeleteLocalGroupAvatarUseCase,
    private val pinRepository: GroupPinRepository
) {
    suspend operator fun invoke(groupId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            deleteLocalGroupAvatar(groupId).getOrThrow()
            titleRepository.deleteLocal(groupId).getOrThrow()
            descriptionRepository.deleteLocal(groupId).getOrThrow()
            pinRepository.deleteLocal(groupId).getOrThrow()
        }
}
