package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.MembershipRepository

class RecordGroupJoinSendFailureUseCase(
    private val repository: MembershipRepository
) {
    suspend operator fun invoke(sourceId: String): Result<Unit> = repository.recordJoinSendFailure(sourceId)
}
