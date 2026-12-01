package com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase

import com.cbgm.sparrow.core.base.messagepart.domain.model.PollPolicy
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.PollHolder
import com.cbgm.sparrow.feature.membership.domain.usecase.ObserveGroupAdministrationUseCase
import kotlinx.coroutines.flow.first

/**
 * Whether a member may close the poll in [poll]: only its creator or a group admin may.
 * A null [closerContactId] is the local user, otherwise it is the remote member who closed the poll.
 */
class CheckPollClosePermissionUseCase(
    private val observeGroupAdministration: ObserveGroupAdministrationUseCase
) {
    suspend operator fun invoke(
        groupId: String,
        poll: PollHolder,
        closerContactId: String?
    ): Result<Boolean> =
        safeSuspendCall(logFailure = false) {
            val administration = observeGroupAdministration(groupId).first()
            if (closerContactId == null) {
                PollPolicy.canClose(isCreator = poll.isMine, isAdmin = administration.isLocalAdmin)
            } else {
                PollPolicy.canClose(
                    isCreator = !poll.isMine && poll.senderContactId == closerContactId,
                    isAdmin = closerContactId in administration.adminContactIds
                )
            }
        }
}
