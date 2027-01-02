package com.cbgm.sparrow.feature.membership.domain.usecase
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemoval
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class AuthorizeIncomingGroupRemovalUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        removal: GroupMemberRemoval,
        senderContactId: String
    ): Result<Boolean> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.authorizeIncomingGroupRemoval(
                removal,
                senderContactId,
                localIdentity = localIdentity
            ).getOrThrow()
        }
}
