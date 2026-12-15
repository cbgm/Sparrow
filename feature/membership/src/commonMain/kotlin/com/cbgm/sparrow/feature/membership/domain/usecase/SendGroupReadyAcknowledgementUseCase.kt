package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class SendGroupReadyAcknowledgementUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupSigner: GetLocalGroupSignerUseCase
) {
    suspend operator fun invoke(
        groupId: String,
        epoch: Int,
        welcomePacketId: String,
        recipientContactId: String
    ): Result<Unit> =
        getLocalGroupSigner().mapCatching { signer ->
            repository.sendGroupReadyAcknowledgement(
                groupId = groupId,
                epoch = epoch,
                welcomePacketId = welcomePacketId,
                recipientContactId = recipientContactId,
                signer = signer
            ).getOrThrow()
        }
}
