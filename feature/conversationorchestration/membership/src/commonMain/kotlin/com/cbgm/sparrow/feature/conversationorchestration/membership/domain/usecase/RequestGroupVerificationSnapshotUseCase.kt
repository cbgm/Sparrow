package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.usecase.SendProtocolPacketUseCase
import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupVerificationPacketRepository

/** An active member asks the admin for the current verification rows. Inactive members stay silent. */
class RequestGroupVerificationSnapshotUseCase(
    private val verificationInputs: GroupVerificationInputsUseCase,
    private val loadSigner: LoadGroupVerificationSignerUseCase,
    private val groupVerificationPacketRepository: GroupVerificationPacketRepository,
    private val sendProtocolPacket: SendProtocolPacketUseCase
) {
    suspend operator fun invoke(groupId: String, adminContactId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val membership =
                verificationInputs.membershipContext(groupId).getOrThrow()
                    .memberships.singleOrNull() ?: return@safeSuspendCall
            if (!membership.isActive) return@safeSuspendCall
            val signer = loadSigner().getOrThrow()
            val packet = groupVerificationPacketRepository.createSnapshotRequest(groupId, membership.sourceInvitationId, signer).getOrThrow()
            sendProtocolPacket(contactId = adminContactId, packet = packet).getOrThrow()
        }
}
