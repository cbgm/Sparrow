package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

/** Asks the admins of the user's groups to sign its new number; returns the groups the user administers itself. */
class AnnounceGroupPhoneNumberUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(phoneNumber: String, changedAtEpochMilliseconds: Long): Result<List<String>> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.announcePhoneNumber(phoneNumber, changedAtEpochMilliseconds, localIdentity).getOrThrow()
        }
}
