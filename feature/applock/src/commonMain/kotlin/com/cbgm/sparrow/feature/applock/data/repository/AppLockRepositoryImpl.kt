package com.cbgm.sparrow.feature.applock.data.repository

import com.cbgm.sparrow.core.crypto.constantTimeEquals
import com.cbgm.sparrow.core.crypto.random.SecureRandomGenerator
import com.cbgm.sparrow.core.util.extensions.hexToByteArray
import com.cbgm.sparrow.core.util.extensions.toHexString
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.data.database.security.DatabaseKeyProtection
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockPatternHashDataSource
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockSettingsLocalDataSource
import com.cbgm.sparrow.feature.applock.domain.model.AppLockConfiguration
import com.cbgm.sparrow.feature.applock.domain.model.AppLockFailedAttemptLimit
import com.cbgm.sparrow.feature.applock.domain.model.AppLockPattern
import com.cbgm.sparrow.feature.applock.domain.model.AppLockPatternMatch
import com.cbgm.sparrow.feature.applock.domain.model.AppLockTimeout
import com.cbgm.sparrow.feature.applock.domain.model.WipePatternMustDifferException
import com.cbgm.sparrow.feature.applock.domain.repository.AppLockRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

internal class AppLockRepositoryImpl(
    private val appLockSettingsLocalDataSource: AppLockSettingsLocalDataSource,
    private val appLockPatternHashDataSource: AppLockPatternHashDataSource,
    private val secureRandomGenerator: SecureRandomGenerator,
    private val databaseKey: DatabaseKeyProtection
) : AppLockRepository {
    private val logger = SparrowLog.withTag("AppLockRepository")

    override fun observeEnabled(): Flow<Boolean> = appLockSettingsLocalDataSource.observeEnabled()

    override fun observeSettingsIntegrity(): Flow<Unit> = appLockSettingsLocalDataSource.observeIntegrity()

    override fun observeConfiguration(): Flow<AppLockConfiguration> =
        combine(
            appLockSettingsLocalDataSource.observeEnabled(),
            appLockSettingsLocalDataSource.observeTimeout(),
            appLockSettingsLocalDataSource.observeWipePattern(),
            appLockSettingsLocalDataSource.observeWipeAfterFailedAttempts()
        ) { enabled, timeout, wipePattern, wipeAfterFailedAttempts ->
            AppLockConfiguration(
                enabled = enabled,
                timeout = AppLockTimeout.entries.firstOrNull { it.name == timeout } ?: AppLockTimeout.DEFAULT,
                hasWipePattern = wipePattern != null,
                wipeAfterFailedAttempts = wipeAfterFailedAttempts?.let(::parseAttemptLimit)
            )
        }

    override suspend fun setTimeout(timeout: AppLockTimeout): Result<Unit> =
        safeSuspendCall { appLockSettingsLocalDataSource.setTimeout(timeout.name) }
            .onFailure { error -> logger.error(error) { "Could not update app-lock timeout" } }

    override suspend fun setWipeAfterFailedAttempts(attempts: Int?): Result<Unit> =
        safeSuspendCall {
            require(AppLockFailedAttemptLimit.fromAttempts(attempts).attempts == attempts) {
                "Unsupported failed-attempt limit: $attempts"
            }
            require(attempts == null || appLockSettingsLocalDataSource.getUnlockPattern() != null) {
                "An unlock pattern must be configured before enabling failed-attempt wiping"
            }
            appLockSettingsLocalDataSource.setWipeAfterFailedAttempts(attempts)
        }.onFailure { error -> logger.error(error) { "Could not update app-lock failed-attempt wipe limit" } }

    override suspend fun recordAttempt(): Result<Boolean> =
        safeSuspendCall {
            val limit = appLockSettingsLocalDataSource.getWipeAfterFailedAttempts()?.let(::parseAttemptLimit) ?: return@safeSuspendCall false
            appLockSettingsLocalDataSource.recordAttempt() >= limit
        }.onFailure { error -> logger.error(error) { "Could not count an app-lock unlock attempt" } }

    override suspend fun resetFailedAttempts(): Result<Unit> =
        safeSuspendCall { appLockSettingsLocalDataSource.resetFailedAttempts() }
            .onFailure { error -> logger.error(error) { "Could not reset the app-lock attempt count" } }

    override suspend fun takeReplacedDeviceLockNotice(): Result<Boolean> =
        safeSuspendCall { appLockSettingsLocalDataSource.takeReplacedDeviceLockFlag() && appLockSettingsLocalDataSource.getUnlockPattern() == null }
            .onFailure { error -> logger.error(error) { "Could not read the setting of the replaced device lock" } }

    // The database key is never bound to a pattern the lock does not know: unbind, save, bind again. If this stops
    // half way, the key is only Keystore-protected until the next unlock binds it (unlockProtectedData).
    override suspend fun saveUnlockPattern(pattern: List<Int>): Result<Unit> =
        safeSuspendCall {
            databaseKey.unbindFromPattern()
            appLockSettingsLocalDataSource.setUnlockPattern(hashPattern(pattern))
            bindDatabaseKey(pattern)
        }.onFailure { error -> logger.error(error) { "Could not save app-lock unlock pattern" } }

    override suspend fun saveWipePattern(pattern: List<Int>): Result<Unit> =
        safeSuspendCall {
            val unlockPattern = requireNotNull(appLockSettingsLocalDataSource.getUnlockPattern()) {
                "An unlock pattern must be configured before a wipe pattern"
            }
            if (matches(pattern, unlockPattern)) throw WipePatternMustDifferException()
            appLockSettingsLocalDataSource.setWipePattern(hashPattern(pattern))
        }.onFailure { error ->
            if (error !is WipePatternMustDifferException) logger.error(error) { "Could not save app-lock wipe pattern" }
        }

    override suspend fun removeUnlockPattern(): Result<Unit> =
        safeSuspendCall {
            databaseKey.unbindFromPattern()
            appLockSettingsLocalDataSource.removeUnlockPattern()
        }
            .onFailure { error -> logger.error(error) { "Could not remove app-lock unlock pattern" } }

    override suspend fun removeWipePattern(): Result<Unit> =
        safeSuspendCall { appLockSettingsLocalDataSource.removeWipePattern() }
            .onFailure { error -> logger.error(error) { "Could not remove app-lock wipe pattern" } }

    override suspend fun verifyPattern(pattern: List<Int>): Result<AppLockPatternMatch> =
        safeSuspendCall {
            val unlockVerifier = appLockSettingsLocalDataSource.getUnlockPattern() ?: return@safeSuspendCall AppLockPatternMatch.NO_MATCH
            // Both are computed every time (a stand-in without wipe pattern), so the time taken does not reveal one.
            val wipeVerifier = appLockSettingsLocalDataSource.getWipePattern()
            val unlockMatches = matches(pattern, unlockVerifier)
            val wipeMatches = matches(pattern, wipeVerifier ?: PLACEHOLDER_VERIFIER) && wipeVerifier != null
            when {
                unlockMatches -> AppLockPatternMatch.UNLOCK
                wipeMatches -> AppLockPatternMatch.WIPE
                else -> AppLockPatternMatch.NO_MATCH
            }
        }.onFailure { error -> logger.error(error) { "Could not verify app-lock pattern" } }

    override suspend fun unlockProtectedData(pattern: List<Int>): Result<Unit> =
        safeSuspendCall {
            val salt = databaseKey.patternKeySalt()
            when {
                salt == null -> bindDatabaseKey(pattern)
                databaseKey.isUnlocked() -> Unit
                else -> check(databaseKey.unlock(appLockPatternHashDataSource.derive(pattern.encode(), salt))) {
                    "The database key does not open with the unlock pattern"
                }
            }
        }.onFailure { error -> logger.error(error) { "Could not open the protected app data" } }

    private suspend fun bindDatabaseKey(pattern: List<Int>) {
        val salt = newSalt()
        databaseKey.bindToPattern(appLockPatternHashDataSource.derive(pattern.encode(), salt), salt)
    }

    private suspend fun newSalt(): ByteArray {
        val salt = secureRandomGenerator.generateBytes(AppLockPatternHashDataSource.SALT_SIZE).getOrThrow()
        require(salt.size == AppLockPatternHashDataSource.SALT_SIZE) { "Secure random generator returned an invalid salt length" }
        return salt
    }

    private suspend fun hashPattern(pattern: List<Int>): String {
        val salt = newSalt()
        val verifier = appLockPatternHashDataSource.derive(pattern.encode(), salt)
        return "$VERIFIER_PREFIX${salt.toHexString()}:${verifier.toHexString()}"
    }

    private suspend fun matches(pattern: List<Int>, storedVerifier: String): Boolean {
        val parts = storedVerifier.removePrefix(VERIFIER_PREFIX).split(':')
        require(storedVerifier.startsWith(VERIFIER_PREFIX) && parts.size == 2) { "Stored app-lock pattern has an invalid format" }
        val salt = parts[0].hexToByteArray()
        val expected = parts[1].hexToByteArray()
        require(salt.size == AppLockPatternHashDataSource.SALT_SIZE && expected.size == AppLockPatternHashDataSource.VERIFIER_SIZE) {
            "Stored app-lock pattern has an invalid length"
        }
        return appLockPatternHashDataSource.derive(pattern.encode(), salt).constantTimeEquals(expected)
    }

    // Length first, then the dot indices: the same dots in another order or count never give the same input.
    private fun List<Int>.encode(): ByteArray {
        require(AppLockPattern.isValid(this)) { "An app-lock pattern needs ${AppLockPattern.MIN_LENGTH} to 9 different dots" }
        return ByteArray(size + 1).also { encoded ->
            encoded[0] = size.toByte()
            forEachIndexed { index, dot -> encoded[index + 1] = dot.toByte() }
        }
    }

    private fun parseAttemptLimit(value: String): Int {
        val attempts = value.toInt()
        require(AppLockFailedAttemptLimit.fromAttempts(attempts).attempts == attempts) { "Stored failed-attempt limit is invalid" }
        return attempts
    }

    private companion object {
        const val VERIFIER_PREFIX = "argon2id-v1:"

        // A well-formed verifier no pattern produces in practice; it only makes the wipe check take its usual time.
        val PLACEHOLDER_VERIFIER = VERIFIER_PREFIX + "00".repeat(AppLockPatternHashDataSource.SALT_SIZE) + ":" +
            "00".repeat(AppLockPatternHashDataSource.VERIFIER_SIZE)
    }
}
