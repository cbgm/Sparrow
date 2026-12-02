package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.domain.usecase.GetRemoteIdentityUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.GetGroupPinSenderSigningKeyUseCase

/**
 * The signing key that names a group member to every other member: the local user's ([isMine]) or contact
 * [contactId]'s group key; an earlier member falls back to their pinned identity. Null when neither is known.
 * Receivers resolve it back with [ResolveIncomingPinSenderUseCase].
 */
class ResolveGroupMemberSigningKeyUseCase(
    private val getGroupPinSenderSigningKey: GetGroupPinSenderSigningKeyUseCase,
    private val getRemoteIdentity: GetRemoteIdentityUseCase
) {
    suspend operator fun invoke(groupId: String, isMine: Boolean, contactId: String?): Result<ByteArray?> =
        safeSuspendCall(logFailure = false) {
            getGroupPinSenderSigningKey(groupId = groupId, isMine = isMine, senderContactId = contactId).getOrThrow()
                ?: contactId
                    ?.takeUnless { isMine }
                    ?.let { remoteContactId -> getRemoteIdentity(remoteContactId).getOrThrow()?.signingPublicKey?.copyOf() }
        }
}
