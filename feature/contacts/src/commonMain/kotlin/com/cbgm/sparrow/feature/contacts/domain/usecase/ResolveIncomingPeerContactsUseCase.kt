package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.core.util.phone.PhoneNumberNormalizer
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.contacts.domain.model.IncomingPeerContactCandidate
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactRepository
import com.cbgm.sparrow.feature.identity.domain.usecase.RequireLocalPhoneNumberUseCase

/** Resolve contact IDs only after the caller has authenticated the packet. Null marks the local peer. */
class ResolveIncomingPeerContactsUseCase(
    private val contacts: ContactRepository,
    private val requireLocalPhoneNumber: RequireLocalPhoneNumberUseCase,
    private val phoneNumberNormalizer: PhoneNumberNormalizer
) {
    suspend operator fun invoke(
        candidates: List<IncomingPeerContactCandidate>,
        senderContactId: String,
        senderSigningPublicKey: ByteArray,
        localSigningPublicKey: ByteArray?
    ): Result<List<String?>> = safeSuspendCall(logFailure = false) {
        val localPhoneNumber = requireLocalPhoneNumber().getOrNull()
            ?.let { phoneNumberNormalizer.normalize(it).getOrNull() }
        candidates.map { candidate ->
            val isLocalSigningIdentity = localSigningPublicKey != null &&
                candidate.signingPublicKey.isNotEmpty() &&
                candidate.signingPublicKey.contentEquals(localSigningPublicKey)
            val isLocalPhone = localPhoneNumber != null && candidate.phoneNumber
                ?.let { phoneNumberNormalizer.normalize(it).getOrNull() } == localPhoneNumber
            if (isLocalSigningIdentity || isLocalPhone) {
                null
            } else {
                contacts.resolveAuthenticatedPeerContact(
                    senderContactId = senderContactId.takeIf {
                        candidate.signingPublicKey.contentEquals(senderSigningPublicKey)
                    },
                    phoneNumber = candidate.phoneNumber
                ).getOrThrow()
            }
        }
    }
}
