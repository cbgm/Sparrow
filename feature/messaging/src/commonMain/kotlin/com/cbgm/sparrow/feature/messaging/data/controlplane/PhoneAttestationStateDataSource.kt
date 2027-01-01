package com.cbgm.sparrow.feature.messaging.data.controlplane

import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.datastore.DeviceBoundPreferenceKeys
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the next alias claim needs to prove the phone number once: the verification token from the sign-up and the
 * phone verifier's slot. They are also kept on this device until used or expired, because restoring a backup restarts
 * the app right after the verification: without them the number counted as unverified and had to be verified again.
 * They never go into a backup ([keyPrefixes]).
 */
internal class PhoneAttestationStateDataSource(
    private val dataStore: SparrowDataStore
) : DeviceBoundPreferenceKeys {
    private var token: String? = null
    private var tokenReceivedAt = 0L
    private var slot: String? = null
    private var slotExpiresAt = 0L
    private var loaded = false
    private val limitReached = MutableStateFlow(false)

    override val keyPrefixes: Set<String> = setOf(KEY_PREFIX)

    suspend fun keepToken(value: String) {
        token = value
        tokenReceivedAt = SystemClock.nowEpochMilliseconds()
        limitReached.value = false
        dataStore.edit {
            putString(TOKEN_KEY, value)
            putLong(TOKEN_RECEIVED_AT_KEY, tokenReceivedAt)
        }
    }

    suspend fun keepSlot(
        value: String,
        expiresAtEpochMilliseconds: Long
    ) {
        slot = value
        slotExpiresAt = expiresAtEpochMilliseconds
        dataStore.edit {
            putString(SLOT_KEY, value)
            putLong(SLOT_EXPIRES_AT_KEY, expiresAtEpochMilliseconds)
        }
    }

    /** The token is only valid for a limited time; an expired one is dropped instead of sent. */
    suspend fun token(): String? {
        load()
        val age = SystemClock.nowEpochMilliseconds() - tokenReceivedAt
        if (age !in 0..TOKEN_LIFETIME_MILLISECONDS) token = null
        return token
    }

    suspend fun slot(): String? {
        load()
        if (SystemClock.nowEpochMilliseconds() >= slotExpiresAt) slot = null
        return slot
    }

    /** The token proves the number once; it is not sent again after a Control Plane answered its attestation. */
    suspend fun clearToken() {
        token = null
        slot = null
        dataStore.edit {
            removeString(TOKEN_KEY)
            removeLong(TOKEN_RECEIVED_AT_KEY)
            removeString(SLOT_KEY)
            removeLong(SLOT_EXPIRES_AT_KEY)
        }
    }

    fun reportLimitReached() {
        limitReached.value = true
    }

    fun observeLimitReached(): StateFlow<Boolean> = limitReached.asStateFlow()

    // What the previous run kept, once per run; a token or slot kept in this run wins.
    private suspend fun load() {
        if (loaded) return
        loaded = true
        if (token == null) {
            token = dataStore.getString(TOKEN_KEY)
            tokenReceivedAt = dataStore.getLong(TOKEN_RECEIVED_AT_KEY, 0L)
        }
        if (slot == null) {
            slot = dataStore.getString(SLOT_KEY)
            slotExpiresAt = dataStore.getLong(SLOT_EXPIRES_AT_KEY, 0L)
        }
    }

    private companion object {
        // Firebase ID tokens expire after one hour; keep a margin for the clock and the request.
        const val TOKEN_LIFETIME_MILLISECONDS = 50L * 60L * 1_000L

        const val KEY_PREFIX = "phone_attestation_"
        const val TOKEN_KEY = KEY_PREFIX + "token"
        const val TOKEN_RECEIVED_AT_KEY = KEY_PREFIX + "token_received_at"
        const val SLOT_KEY = KEY_PREFIX + "slot"
        const val SLOT_EXPIRES_AT_KEY = KEY_PREFIX + "slot_expires_at"
    }
}
