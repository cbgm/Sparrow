package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

/** Signs a new member list of a group the user administers, with the user's current number. */
class UpdateOwnGroupPhoneNumberUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(groupId: String, context: GroupMembershipContext): Result<Unit> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.updateOwnPhoneNumber(groupId, context, localIdentity).getOrThrow()
        }
}
