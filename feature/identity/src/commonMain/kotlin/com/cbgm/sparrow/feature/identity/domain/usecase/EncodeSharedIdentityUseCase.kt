package com.cbgm.sparrow.feature.identity.domain.usecase

import com.cbgm.sparrow.feature.identity.domain.model.SharedIdentityPayload
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityShareRepository

/** Encodes an identity payload into the text a QR code or share link carries. */
class EncodeSharedIdentityUseCase(
    private val repository: IdentityShareRepository
) {
    operator fun invoke(payload: SharedIdentityPayload): Result<String> = repository.encode(payload)
}
