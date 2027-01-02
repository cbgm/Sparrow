package com.cbgm.sparrow.feature.membership.domain.usecase
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemoval
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class CompleteIncomingGroupRemovalUseCase(
    private val repository: GroupMembershipRepository
) {
    suspend operator fun invoke(removal: GroupMemberRemoval): Result<Unit> =
        repository.completeIncomingGroupRemoval(removal)
}
