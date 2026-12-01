package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.Poll
import com.cbgm.sparrow.core.base.messagepart.domain.model.PollPolicy
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupPinState
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.PinnedPollVoterPolicy

/**
 * A received pin's poll voters mapped from group signing keys ([PinnedPollVoterPolicy]) to this device's contacts,
 * so later votes of the same members replace theirs instead of counting twice. An unknown key stays as it is.
 */
class LocalizePinnedPollVotersUseCase(
    private val resolveIncomingPinSender: ResolveIncomingPinSenderUseCase
) {
    suspend operator fun invoke(pin: GroupPinState, epoch: Int): Result<GroupPinState> =
        safeSuspendCall(logFailure = false) {
            val parts = pin.parts
            if (parts == null || parts.none { part -> part is Poll }) return@safeSuspendCall pin
            pin.copy(parts = parts.map { part -> if (part is Poll) localized(pin.groupId, epoch, part) else part })
        }

    private suspend fun localized(groupId: String, epoch: Int, poll: Poll): Poll {
        val voters = mutableMapOf<String, String>()

        suspend fun localVoter(voterId: String): String =
            voters.getOrPut(voterId) {
                val key = PinnedPollVoterPolicy.signingKeyOf(voterId) ?: return@getOrPut voterId
                val member = resolveIncomingPinSender(groupId, epoch, key).getOrNull()
                when {
                    member == null -> voterId
                    member.isLocal -> PollPolicy.LOCAL_VOTER_ID
                    else -> member.memberContactId ?: voterId
                }
            }
        return poll.copy(
            options = poll.options.map { option ->
                option.copy(voterIds = option.voterIds.mapTo(linkedSetOf()) { voterId -> localVoter(voterId) })
            }
        )
    }
}
