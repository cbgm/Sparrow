package com.cbgm.sparrow.feature.applock.data.datasource

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.data.datastore.DeviceBoundPreferenceKeys
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import com.cbgm.sparrow.feature.applock.domain.model.AppLockFailedAttemptLimit
import com.cbgm.sparrow.feature.applock.domain.model.AppLockSettingsTamperedException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The App Lock settings, each encrypted with [cipher] and bound to its key, plus an encrypted manifest naming the
 * settings that exist. A setting that was altered, added or removed fails with [AppLockSettingsTamperedException].
 */
internal class AppLockSettingsStorage(
    private val dataStore: SparrowDataStore,
    private val cipher: AppLockSettingsCipher
) : DeviceBoundPreferenceKeys {
    override val keyPrefixes: Set<String> = setOf(KEY_PREFIX)

    private val settingsMutex = Mutex()
    private val logger = SparrowLog.withTag("AppLockSettingsStorage")

    fun observeEnabled(): Flow<Boolean> =
        observeSetting(KEY_UNLOCK_PATTERN).map { it != null }

    fun observeTimeout(): Flow<String?> = observeSetting(KEY_APP_LOCK_TIMEOUT)

    fun observeWipePattern(): Flow<String?> = observeSetting(KEY_WIPE_PATTERN)

    fun observeWipeAfterFailedAttempts(): Flow<String?> = observeSetting(KEY_WIPE_AFTER_FAILED_ATTEMPTS)

    fun observeIntegrity(): Flow<Unit> =
        merge(
            *(SETTING_KEYS + KEY_SETTINGS_MANIFEST)
                .map(dataStore::observeString)
                .toTypedArray()
        ).map {
            settingsMutex.withLock { validateSettingsIntegrity() }
        }

    suspend fun getUnlockPattern(): String? = getSetting(KEY_UNLOCK_PATTERN)

    suspend fun getTimeout(): String? = getSetting(KEY_APP_LOCK_TIMEOUT)

    suspend fun getWipePattern(): String? = getSetting(KEY_WIPE_PATTERN)

    suspend fun getWipeAfterFailedAttempts(): String? = getSetting(KEY_WIPE_AFTER_FAILED_ATTEMPTS)

    suspend fun setUnlockPattern(pattern: String) {
        updateSettings {
            this[KEY_UNLOCK_PATTERN] = pattern
            remove(KEY_FAILED_ATTEMPTS)
        }
    }

    suspend fun setWipePattern(pattern: String) {
        updateSettings { this[KEY_WIPE_PATTERN] = pattern }
    }

    suspend fun removeUnlockPattern() {
        updateSettings {
            remove(KEY_UNLOCK_PATTERN)
            remove(KEY_WIPE_PATTERN)
            remove(KEY_WIPE_AFTER_FAILED_ATTEMPTS)
            remove(KEY_FAILED_ATTEMPTS)
        }
    }

    suspend fun removeWipePattern() {
        updateSettings { remove(KEY_WIPE_PATTERN) }
    }

    suspend fun setTimeout(timeout: String) {
        updateSettings { this[KEY_APP_LOCK_TIMEOUT] = timeout }
    }

    suspend fun setWipeAfterFailedAttempts(attempts: Int?) {
        require(AppLockFailedAttemptLimit.fromAttempts(attempts).attempts == attempts) {
            "Unsupported failed-attempt limit: $attempts"
        }
        updateSettings {
            if (attempts == null) {
                remove(KEY_WIPE_AFTER_FAILED_ATTEMPTS)
            } else {
                this[KEY_WIPE_AFTER_FAILED_ATTEMPTS] = attempts.toString()
            }
            remove(KEY_FAILED_ATTEMPTS)
        }
    }

    /** The setting of the app lock of older versions (device unlock); read once and removed. */
    suspend fun takeReplacedDeviceLockFlag(): Boolean {
        val enabled = dataStore.getBoolean(KEY_REPLACED_DEVICE_LOCK_ENABLED, false)
        if (enabled) dataStore.edit { removeBoolean(KEY_REPLACED_DEVICE_LOCK_ENABLED) }
        return enabled
    }

    suspend fun recordAttempt(): Int = settingsMutex.withLock {
        val settings = readSettings().toMutableMap()
        val updated = (settings[KEY_FAILED_ATTEMPTS]?.toInt() ?: 0) + 1
        settings[KEY_FAILED_ATTEMPTS] = updated.toString()
        writeSettings(settings)
        updated
    }

    suspend fun resetFailedAttempts() {
        updateSettings { remove(KEY_FAILED_ATTEMPTS) }
    }

    private fun observeSetting(key: String): Flow<String?> =
        dataStore.observeString(KEY_SETTINGS_MANIFEST).map {
            settingsMutex.withLock { readSettings()[key] }
        }.catch { error ->
            if (error is AppLockSettingsTamperedException) {
                logger.error(error) { "App-lock setting '$key' failed integrity validation" }
                emit(if (key == KEY_UNLOCK_PATTERN) TAMPERED_UNLOCK_PATTERN_SENTINEL else null)
            } else {
                throw error
            }
        }

    private suspend fun getSetting(key: String): String? =
        settingsMutex.withLock { readSettings()[key] }

    private suspend fun validateSettingsIntegrity() {
        readSettings()
    }

    private suspend fun updateSettings(
        update: MutableMap<String, String>.() -> Unit
    ) {
        settingsMutex.withLock {
            val settings = readSettings().toMutableMap()
            settings.update()
            writeSettings(settings)
        }
    }

    private suspend fun readSettings(): Map<String, String> {
        val storedValues = SETTING_KEYS.mapNotNull { key ->
            dataStore.getString(key)?.let { key to it }
        }.toMap()
        val storedManifest = dataStore.getString(KEY_SETTINGS_MANIFEST)

        if (storedManifest == null) {
            // Settings are only ever written with their manifest; a key without one means the settings were deleted.
            if (cipher.hasKey()) throw AppLockSettingsTamperedException()
            // Versions before the pattern lock stored only the timeout, in plain text; it is taken over encrypted.
            val olderVersionTimeout = storedValues[KEY_APP_LOCK_TIMEOUT]
            return when {
                storedValues.isEmpty() -> emptyMap()
                storedValues.keys == setOf(KEY_APP_LOCK_TIMEOUT) && olderVersionTimeout?.startsWith(ENCRYPTED_VALUE_PREFIX) == false ->
                    storedValues.also { writeSettings(it) }
                else -> throw AppLockSettingsTamperedException()
            }
        }

        val manifest = decryptValue(storedManifest, KEY_SETTINGS_MANIFEST)
        val declaredKeys = manifest
            .split('\n')
            .filter(String::isNotEmpty)
            .toSet()
        if (declaredKeys != storedValues.keys || declaredKeys.any { it !in SETTING_KEYS }) {
            throw AppLockSettingsTamperedException()
        }

        return storedValues.mapValues { (key, value) ->
            if (!value.startsWith(ENCRYPTED_VALUE_PREFIX)) {
                throw AppLockSettingsTamperedException()
            }
            decryptValue(value, key)
        }
    }

    private suspend fun writeSettings(settings: Map<String, String>) {
        require(settings.keys.all { it in SETTING_KEYS }) { "Unknown App Lock setting key" }
        val encryptedValues = settings.mapValues { (key, value) -> encryptValue(value, key) }
        val manifest = settings.keys.sorted().joinToString(separator = "\n")
        val encryptedManifest = encryptValue(manifest, KEY_SETTINGS_MANIFEST)

        dataStore.edit {
            SETTING_KEYS.forEach { key ->
                val value = encryptedValues[key]
                if (value == null) {
                    removeString(key)
                } else {
                    putString(key, value)
                }
            }
            putString(KEY_SETTINGS_MANIFEST, encryptedManifest)
        }
    }

    private suspend fun encryptValue(
        plaintext: String,
        key: String
    ): String = ENCRYPTED_VALUE_PREFIX + cipher.encrypt(plaintext, key)

    private suspend fun decryptValue(
        storedValue: String,
        key: String
    ): String {
        if (!storedValue.startsWith(ENCRYPTED_VALUE_PREFIX)) {
            throw AppLockSettingsTamperedException()
        }
        return try {
            cipher.decrypt(storedValue.removePrefix(ENCRYPTED_VALUE_PREFIX), key)
        } catch (error: CancellationException) {
            throw error
        } catch (error: AppLockSettingsTamperedException) {
            throw error
        } catch (error: Exception) {
            throw AppLockSettingsTamperedException(error)
        }
    }

    private companion object {
        const val KEY_PREFIX = "security.app_lock"
        const val KEY_REPLACED_DEVICE_LOCK_ENABLED = "security.app_lock_enabled"
        const val KEY_APP_LOCK_TIMEOUT = "security.app_lock_timeout"
        const val KEY_UNLOCK_PATTERN = "security.app_lock_unlock_pattern"
        const val KEY_WIPE_PATTERN = "security.app_lock_wipe_pattern"
        const val KEY_WIPE_AFTER_FAILED_ATTEMPTS = "security.app_lock_wipe_after_failed_attempts"
        const val KEY_FAILED_ATTEMPTS = "security.app_lock_failed_attempts"
        const val KEY_SETTINGS_MANIFEST = "security.app_lock_integrity"
        const val TAMPERED_UNLOCK_PATTERN_SENTINEL = "tampered"
        val SETTING_KEYS = setOf(
            KEY_APP_LOCK_TIMEOUT,
            KEY_UNLOCK_PATTERN,
            KEY_WIPE_PATTERN,
            KEY_WIPE_AFTER_FAILED_ATTEMPTS,
            KEY_FAILED_ATTEMPTS
        )
    }
}

internal interface AppLockSettingsCipher {
    suspend fun encrypt(plaintext: String, associatedData: String): String

    suspend fun decrypt(ciphertext: String, associatedData: String): String

    suspend fun hasKey(): Boolean

    suspend fun deleteKey()
}

internal const val ENCRYPTED_VALUE_PREFIX = "encrypted-v1:"
