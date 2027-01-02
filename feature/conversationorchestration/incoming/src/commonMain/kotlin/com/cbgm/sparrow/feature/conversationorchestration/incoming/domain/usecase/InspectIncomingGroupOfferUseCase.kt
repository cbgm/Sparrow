package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.contacts.domain.usecase.IsContactBlockedUseCase
import com.cbgm.sparrow.feature.membership.domain.model.GroupInvite
import com.cbgm.sparrow.feature.membership.domain.model.IncomingMembershipOffer
import com.cbgm.sparrow.feature.membership.domain.usecase.InspectIncomingGroupMembershipUseCase

/**
 * The verified group offer, or null when it is dropped: offers of blocked senders and offers that expired before
 * they arrived never enter the inbox or the retry queue.
 */
class InspectIncomingGroupOfferUseCase(
    private val inspectIncomingGroupMembership: InspectIncomingGroupMembershipUseCase,
    private val isContactBlocked: IsContactBlockedUseCase
) {
    suspend operator fun invoke(
        ownerContactId: String,
        invite: GroupInvite,
        receivedAtEpochMilliseconds: Long
    ): Result<IncomingMembershipOffer?> =
        safeSuspendCall(logFailure = false) {
            val offer = inspectIncomingGroupMembership(ownerContactId, invite).getOrThrow()
            offer.takeUnless {
                isContactBlocked(ownerContactId).getOrThrow() ||
                    offer.expiresAtEpochMilliseconds <= receivedAtEpochMilliseconds
            }
        }
}
