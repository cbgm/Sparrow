package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome
import com.cbgm.sparrow.feature.membership.domain.model.OpenedIncomingGroupWelcome
import com.cbgm.sparrow.feature.membership.domain.model.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

/**
 * An admin who leaves creates the epoch it leaves with, so it still knows that key. The first admin named in that
 * welcome rotates once more right away; exactly one member does it, so no two rotations race.
 */
class RotateGroupKeyAfterAdminLeftUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(welcome: OpenedIncomingGroupWelcome, groupWelcome: GroupWelcome): Result<Unit> {
        val continuingAdmin = groupWelcome.members.firstOrNull { member -> member.role.isGroupAdminRole() }
        val isLocalAdmin = continuingAdmin?.signingPublicKey?.contentEquals(welcome.localSigningPublicKey) == true
        if (!welcome.authorityLeft || !isLocalAdmin) return Result.success(Unit)
        return getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.rotateAfterAdminLeft(
                groupId = groupWelcome.groupId,
                expectedEpoch = groupWelcome.epoch,
                context = GroupMembershipContext(groupWelcome.title, groupWelcome.createdAtEpochMilliseconds),
                localIdentity = localIdentity
            ).getOrThrow()
        }
    }
}
