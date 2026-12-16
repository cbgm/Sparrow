package com.cbgm.sparrow.feature.messaging.data.controlplane

import com.cbgm.sparrow.core.util.time.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the next alias claim needs to prove the phone number once: the verification token from the sign-up and the
 * phone verifier's slot. Both live in memory only; a new verification or a restart starts over.
 */
internal class PhoneAttestationStateDataSource {
    private var token: String? = null
    private var tokenReceivedAt = 0L
    private var slot: String? = null
    private var slotExpiresAt = 0L
    private val limitReached = MutableStateFlow(false)

    fun keepToken(value: String) {
        token = value
        tokenReceivedAt = SystemClock.nowEpochMilliseconds()
        limitReached.value = false
    }

    fun keepSlot(
        value: String,
        expiresAtEpochMilliseconds: Long
    ) {
        slot = value
        slotExpiresAt = expiresAtEpochMilliseconds
    }

    /** The token is only valid for a limited time; an expired one is dropped instead of sent. */
    fun token(): String? {
        val age = SystemClock.nowEpochMilliseconds() - tokenReceivedAt
        if (age !in 0..TOKEN_LIFETIME_MILLISECONDS) token = null
        return token
    }

    fun slot(): String? {
        if (SystemClock.nowEpochMilliseconds() >= slotExpiresAt) slot = null
        return slot
    }

    /** The token proves the number once; it is not sent again after a Control Plane answered its attestation. */
    fun clearToken() {
        token = null
        slot = null
    }

    fun reportLimitReached() {
        limitReached.value = true
    }

    fun observeLimitReached(): StateFlow<Boolean> = limitReached.asStateFlow()

    private companion object {
        // Firebase ID tokens expire after one hour; keep a margin for the clock and the request.
        const val TOKEN_LIFETIME_MILLISECONDS = 50L * 60L * 1_000L
    }
}
