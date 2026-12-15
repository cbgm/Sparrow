package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalPublicIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalSigningKeyPairUseCase
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupSigner

class GetLocalGroupSignerUseCase(
    private val getLocalPublicIdentity: GetLocalPublicIdentityUseCase,
    private val getLocalSigningKeyPair: GetLocalSigningKeyPairUseCase
) {
    suspend operator fun invoke(): Result<LocalGroupSigner> =
        safeSuspendCall(logFailure = false) {
            LocalGroupSigner(
                publicIdentity = getLocalPublicIdentity().getOrThrow(),
                signingKeyPair = getLocalSigningKeyPair().getOrThrow()
            )
        }
}
