package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupVerificationPacketRepository
import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.repository.GroupVerificationRepository
import com.cbgm.sparrow.feature.messaging.domain.repository.ProtocolOutbox
import com.cbgm.sparrow.protocol.codec.enqueue

/** The admin sends its signed verification rows to one current member. */
class SendGroupVerificationSnapshotUseCase(
    private val verificationRepository: GroupVerificationRepository,
    private val loadSigner: LoadGroupVerificationSignerUseCase,
    private val groupVerificationPacketRepository: GroupVerificationPacketRepository,
    private val protocolOutbox: ProtocolOutbox
) {
    suspend operator fun invoke(groupId: String, recipientContactId: String): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            val signer = loadSigner().getOrThrow()
            val rows = verificationRepository.findRows(groupId).getOrThrow()
            val packet = groupVerificationPacketRepository.createSnapshot(groupId, recipientContactId, rows, signer).getOrThrow()
            protocolOutbox.enqueue(contactId = recipientContactId, packet = packet).getOrThrow()
        }
}
