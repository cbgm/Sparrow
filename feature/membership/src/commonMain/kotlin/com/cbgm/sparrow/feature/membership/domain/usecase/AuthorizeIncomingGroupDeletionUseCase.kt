package com.cbgm.sparrow.feature.membership.domain.usecase
import com.cbgm.sparrow.feature.membership.domain.model.GroupConversationDeletion
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

class AuthorizeIncomingGroupDeletionUseCase(
    private val repository: GroupMembershipRepository
) {
    suspend operator fun invoke(
        deletion: GroupConversationDeletion,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray
    ): Result<Unit> = repository.authorizeIncomingGroupDeletion(deletion, ownerContactId, ownerSigningPublicKey)
}
