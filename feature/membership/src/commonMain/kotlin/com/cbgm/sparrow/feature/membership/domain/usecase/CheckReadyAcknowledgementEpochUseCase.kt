package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.membership.domain.model.GroupReadyAcknowledgement
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

/**
 * The owner discards old epoch keys on rotation, so a ready acknowledgement of an older epoch is obsolete and
 * changes nothing. A future epoch is not obsolete here; Membership rejects it when it receives the packet.
 */
class CheckReadyAcknowledgementEpochUseCase(
    private val repository: GroupMembershipRepository
) {
    suspend fun isObsolete(acknowledgement: GroupReadyAcknowledgement): Result<Boolean> =
        safeSuspendCall(logFailure = false) { acknowledgement.epoch < repository.getCurrentEpoch(acknowledgement.groupId).getOrThrow() }

    /** Whether the acknowledged epoch was not rotated while Membership processed the acknowledgement. */
    suspend fun isStillCurrent(acknowledgement: GroupReadyAcknowledgement): Result<Boolean> =
        safeSuspendCall(logFailure = false) { acknowledgement.epoch == repository.getCurrentEpoch(acknowledgement.groupId).getOrThrow() }
}
