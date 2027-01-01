package com.cbgm.sparrow.feature.messaging.domain.repository

import com.cbgm.sparrow.feature.messaging.domain.model.PhoneVerificationSlotStatus
import kotlinx.coroutines.flow.Flow

/** Proving the phone number to the current network's phone verifier. */
interface PhoneAttestationRepository {
    /** Keeps the sign-up's verification token for the next alias claim, in memory only, until used or expired. */
    suspend fun keepToken(token: String)

    /** Returns once no verification token waits for an alias claim any more. */
    suspend fun awaitTokenUsed(): Result<Unit>

    /** Reserves a sign-up slot at the phone verifier before the SMS is sent and keeps it for the attestation. */
    suspend fun reserveSlot(): Result<PhoneVerificationSlotStatus>

    /** True while the phone verifier's daily maximum keeps the number unverified. */
    fun observeLimitReached(): Flow<Boolean>
}
