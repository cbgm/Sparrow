package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.model.GroupAdminContext
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalSigningKeyPairUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.AuthorizeGroupMetadataUseCase

/** Fails unless the local member is a group admin; the context signs and addresses group metadata. */
class RequireGroupAdminContextUseCase(
    private val authorizeGroupMetadata: AuthorizeGroupMetadataUseCase,
    private val getLocalSigningKeyPair: GetLocalSigningKeyPairUseCase
) {
    suspend operator fun invoke(groupId: String, action: String): Result<GroupAdminContext> =
        safeSuspendCall(logFailure = false) {
            require(groupId.isNotBlank()) { "Group ID must not be blank" }
            val signingKeyPair = getLocalSigningKeyPair().getOrThrow()
            val authorized = authorizeGroupMetadata.send(
                groupId = groupId,
                localSigningPublicKey = signingKeyPair.publicKey,
                action = action
            ).getOrThrow()
            GroupAdminContext(
                groupId = groupId,
                epoch = authorized.epoch,
                signingKeyPair = signingKeyPair,
                recipientContactIds = authorized.recipientContactIds
            )
        }

    /** Like [invoke] for metadata addressed to one member, who must be an active recipient. */
    suspend fun forRecipient(groupId: String, action: String, contactId: String): Result<GroupAdminContext> =
        safeSuspendCall(logFailure = false) {
            val context = invoke(groupId, action).getOrThrow()
            check(contactId in context.recipientContactIds) { "Contact is not an active group member" }
            context
        }
}
