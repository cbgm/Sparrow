package com.cbgm.sparrow.feature.messaging.data.controlplane

import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.datastore.DeviceBoundPreferenceKeys
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * What the next alias claim needs to prove the phone number once: the verification token from the sign-up, in memory
 * only and never stored, and the phone verifier's slot. The slot is kept on this device until used or expired, so a
 * restart does not take a second one of the day; it never goes into a backup ([keyPrefixes]).
 */
internal class PhoneAttestationStateDataSource(
    private val dataStore: SparrowDataStore
) : DeviceBoundPreferenceKeys {
    private val token = MutableStateFlow<String?>(null)
    private var tokenReceivedAt = 0L
    private var slot: String? = null
    private var slotExpiresAt = 0L
    private var slotLoaded = false
    private val limitReached = MutableStateFlow(false)

    override val keyPrefixes: Set<String> = setOf(KEY_PREFIX)

    fun keepToken(value: String) {
        tokenReceivedAt = SystemClock.nowEpochMilliseconds()
        token.value = value
        limitReached.value = false
    }

    suspend fun keepSlot(
        value: String,
        expiresAtEpochMilliseconds: Long
    ) {
        slot = value
        slotExpiresAt = expiresAtEpochMilliseconds
        slotLoaded = true
        dataStore.edit {
            putString(SLOT_KEY, value)
            putLong(SLOT_EXPIRES_AT_KEY, expiresAtEpochMilliseconds)
        }
    }

    /** The token is only valid for a limited time; an expired one is dropped instead of sent. */
    fun token(): String? {
        val age = SystemClock.nowEpochMilliseconds() - tokenReceivedAt
        if (age !in 0..TOKEN_LIFETIME_MILLISECONDS) token.value = null
        return token.value
    }

    /** Returns once no token waits for an alias claim any more: it was used, dropped or never kept. */
    suspend fun awaitTokenUsed() {
        token.first { value -> value == null }
    }

    suspend fun slot(): String? {
        loadSlot()
        if (SystemClock.nowEpochMilliseconds() >= slotExpiresAt) slot = null
        return slot
    }

    /** The token proves the number once; it is not sent again after a Control Plane answered its attestation. */
    suspend fun clearToken() {
        token.value = null
        slot = null
        slotLoaded = true
        dataStore.edit {
            removeString(SLOT_KEY)
            removeLong(SLOT_EXPIRES_AT_KEY)
        }
    }

    fun reportLimitReached() {
        limitReached.value = true
    }

    fun observeLimitReached(): StateFlow<Boolean> = limitReached.asStateFlow()

    private suspend fun loadSlot() {
        if (slotLoaded) return
        slotLoaded = true
        slot = dataStore.getString(SLOT_KEY)
        slotExpiresAt = dataStore.getLong(SLOT_EXPIRES_AT_KEY, 0L)
    }

    private companion object {
        // Firebase ID tokens expire after one hour; keep a margin for the clock and the request.
        const val TOKEN_LIFETIME_MILLISECONDS = 50L * 60L * 1_000L

        const val KEY_PREFIX = "phone_attestation_"
        const val SLOT_KEY = KEY_PREFIX + "slot"
        const val SLOT_EXPIRES_AT_KEY = KEY_PREFIX + "slot_expires_at"
    }
}
