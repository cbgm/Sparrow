package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.MembershipVerificationSnapshot
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository
import kotlinx.coroutines.flow.Flow

class ObserveMembershipVerificationSnapshotUseCase(
    private val repository: GroupMembershipRepository
) {
    operator fun invoke(groupId: String): Flow<MembershipVerificationSnapshot> =
        repository.observeVerificationSnapshot(groupId)
}
