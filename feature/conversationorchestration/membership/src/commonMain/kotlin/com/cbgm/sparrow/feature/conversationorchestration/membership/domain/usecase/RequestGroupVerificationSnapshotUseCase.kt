package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupVerificationPacketRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.ProtocolOutbox
import com.cbgm.sparrow.protocol.codec.enqueue

/** An active member asks the admin for the current verification rows. Inactive members stay silent. */
class RequestGroupVerificationSnapshotUseCase(
    private val verificationInputs: GroupVerificationInputsUseCase,
    private val loadSigner: LoadGroupVerificationSignerUseCase,
    private val groupVerificationPacketRepository: GroupVerificationPacketRepository,
    private val protocolOutbox: ProtocolOutbox
) {
    suspend operator fun invoke(groupId: String, adminContactId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val membership =
                verificationInputs.membershipContext(groupId).getOrThrow()
                    .memberships.singleOrNull() ?: return@safeSuspendCall
            if (!membership.isActive) return@safeSuspendCall
            val signer = loadSigner().getOrThrow()
            val packet = groupVerificationPacketRepository.createSnapshotRequest(groupId, membership.sourceInvitationId, signer).getOrThrow()
            protocolOutbox.enqueue(contactId = adminContactId, packet = packet).getOrThrow()
        }
}
