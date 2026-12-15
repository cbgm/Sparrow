package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalPublicIdentityUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalSigningKeyPairUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.RequireLocalPhoneNumberUseCase
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity

class GetLocalGroupIdentityUseCase(
    private val getLocalPublicIdentity: GetLocalPublicIdentityUseCase,
    private val getLocalSigningKeyPair: GetLocalSigningKeyPairUseCase,
    private val requireLocalPhoneNumber: RequireLocalPhoneNumberUseCase
) {
    suspend operator fun invoke(): Result<LocalGroupIdentity> =
        safeSuspendCall(logFailure = false) {
            LocalGroupIdentity(
                publicIdentity = getLocalPublicIdentity().getOrThrow(),
                signingKeyPair = getLocalSigningKeyPair().getOrThrow(),
                phoneNumber = requireLocalPhoneNumber().getOrThrow()
            )
        }
}
