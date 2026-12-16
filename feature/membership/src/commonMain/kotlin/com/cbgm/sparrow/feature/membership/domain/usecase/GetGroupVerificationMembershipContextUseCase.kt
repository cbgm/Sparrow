package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupVerificationMembershipContext
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class GetGroupVerificationMembershipContextUseCase(
    private val repository: GroupMembershipRepository
) {
    suspend operator fun invoke(groupId: String): Result<GroupVerificationMembershipContext> =
        repository.getVerificationMembershipContext(groupId)
}
