package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.membership.domain.model.GroupReadyAcknowledgement
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcomePacketIds
import com.cbgm.sparrow.feature.membership.domain.model.MembershipHandshake
import com.cbgm.sparrow.feature.membership.domain.repository.MembershipRepository

/**
 * The membership a ready acknowledgement activated, or null when its welcome belongs to no
 * membership of [memberContactId] that is active in the group.
 */
class FindReadyAcknowledgedMembershipUseCase(
    private val repository: MembershipRepository
) {
    suspend operator fun invoke(
        memberContactId: String,
        acknowledgement: GroupReadyAcknowledgement
    ): Result<MembershipHandshake?> =
        safeSuspendCall(logFailure = false) {
            GroupWelcomePacketIds.sourceIdOf(acknowledgement.welcomePacketId, acknowledgement.groupId, acknowledgement.epoch)
                ?.let { sourceId -> repository.getHandshake(sourceId).getOrThrow() }
                ?.takeIf { handshake -> handshake.isActiveMembershipOf(acknowledgement.groupId, memberContactId) }
        }
}
