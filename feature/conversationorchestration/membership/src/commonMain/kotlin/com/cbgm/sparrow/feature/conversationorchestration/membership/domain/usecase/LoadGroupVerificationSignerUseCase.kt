package com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.model.GroupVerificationSigner
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalPublicIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalSigningKeyPairUseCase

class LoadGroupVerificationSignerUseCase(
    private val getLocalPublicIdentity: GetLocalPublicIdentityUseCase,
    private val getLocalSigningKeyPair: GetLocalSigningKeyPairUseCase
) {
    suspend operator fun invoke(): Result<GroupVerificationSigner> =
        safeSuspendCall(logFailure = false) {
            GroupVerificationSigner(
                identity = getLocalPublicIdentity().getOrThrow(),
                signingKeyPair = getLocalSigningKeyPair().getOrThrow()
            )
        }
}
