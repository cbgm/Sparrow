package com.cbgm.sparrow.feature.applock.data.repository

import com.cbgm.sparrow.core.crypto.random.SecureRandomGenerator
import com.cbgm.sparrow.core.util.extensions.hexToByteArray
import com.cbgm.sparrow.core.util.extensions.toHexString
import com.cbgm.sparrow.data.database.security.DatabaseKeyProtection
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import com.cbgm.sparrow.data.datastore.createSparrowDataStore
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockPatternHashDataSource
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockSettingsCipherDataSource
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockSettingsLocalDataSource
import com.cbgm.sparrow.feature.applock.data.datasource.ENCRYPTED_VALUE_PREFIX
import com.cbgm.sparrow.feature.applock.domain.model.AppLockPatternMatch
import com.cbgm.sparrow.feature.applock.domain.model.AppLockSettingsTamperedException
import com.cbgm.sparrow.feature.applock.domain.model.AppLockTimeout
import com.cbgm.sparrow.feature.applock.domain.model.WipePatternMustDifferException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AppLockRepositoryImplTest {
    @Test
    fun missingSettingsManifestWithPlatformKeyIsTampering() =
        runTest {
            val settingsStorage = AppLockSettingsLocalDataSource(
                dataStore = newTestDataStore(),
                appLockSettingsCipherDataSource = TestAppLockSettingsCipher(keyExists = true)
            )

            assertTrue(settingsStorage.observeEnabled().first())
            assertEquals(null, settingsStorage.observeTimeout().first())
            assertFailsWith<AppLockSettingsTamperedException> {
                settingsStorage.observeIntegrity().first()
            }
        }

    @Test
    fun unlockAndWipePatternsAreDistinctAndRemovalKeepsSettingsConsistent() =
        runTest {
            val store = newTestDataStore()
            val cipher = TestAppLockSettingsCipher()
            val settingsStorage = AppLockSettingsLocalDataSource(store, cipher)
            val repository = AppLockRepositoryImpl(
                appLockSettingsLocalDataSource = settingsStorage,
                appLockPatternHashDataSource = TestPatternHasher(),
                secureRandomGenerator = TestSecureRandomGenerator(),
                databaseKey = TestDatabaseKeyProtection()
            )
            val unlockPattern = listOf(0, 1, 2, 5)
            val wipePattern = listOf(6, 3, 4, 7)
            val unrelatedPattern = listOf(0, 3, 6, 7)

            repository.saveUnlockPattern(unlockPattern).getOrThrow()
            repository.setTimeout(AppLockTimeout.ONE_MINUTE).getOrThrow()
            val storedUnlockVerifier = store.getString("security.app_lock_unlock_pattern").orEmpty()
            assertTrue(storedUnlockVerifier.startsWith(ENCRYPTED_VALUE_PREFIX))
            val storedPlaintextVerifier = settingsStorage.getUnlockPattern().orEmpty()
            assertTrue(storedPlaintextVerifier.startsWith("argon2id-v1:"))
            val verifierParts = storedPlaintextVerifier.removePrefix("argon2id-v1:").split(':')
            assertEquals(2, verifierParts.size)
            assertEquals(16, verifierParts[0].length / 2)
            assertEquals(32, verifierParts[1].length / 2)
            assertTrue(repository.observeEnabled().first())
            assertEquals(AppLockPatternMatch.UNLOCK, repository.verifyPattern(unlockPattern).getOrThrow())
            assertEquals(AppLockPatternMatch.NO_MATCH, repository.verifyPattern(unrelatedPattern).getOrThrow())
            assertEquals(storedUnlockVerifier, store.getString("security.app_lock_unlock_pattern"))
            assertTrue(store.getString("security.app_lock_integrity")!!.startsWith(ENCRYPTED_VALUE_PREFIX))
            assertEquals("ONE_MINUTE", settingsStorage.getTimeout())
            assertTrue(!storedUnlockVerifier.contains("0,1,2,5"))

            val duplicateWipe = repository.saveWipePattern(unlockPattern).exceptionOrNull()
            assertIs<WipePatternMustDifferException>(duplicateWipe)

            repository.saveWipePattern(wipePattern).getOrThrow()
            assertEquals(AppLockPatternMatch.WIPE, repository.verifyPattern(wipePattern).getOrThrow())
            assertTrue(repository.observeConfiguration().first().hasWipePattern)

            repository.setWipeAfterFailedAttempts(3).getOrThrow()
            assertEquals(3, repository.observeConfiguration().first().wipeAfterFailedAttempts)
            assertEquals("3", settingsStorage.getWipeAfterFailedAttempts())
            assertEquals(false, repository.recordAttempt().getOrThrow())
            assertTrue(store.getString("security.app_lock_failed_attempts")!!.startsWith(ENCRYPTED_VALUE_PREFIX))
            assertEquals(false, repository.recordAttempt().getOrThrow())
            assertEquals(true, repository.recordAttempt().getOrThrow())
            repository.resetFailedAttempts().getOrThrow()
            assertEquals(false, repository.recordAttempt().getOrThrow())

            repository.removeWipePattern().getOrThrow()
            assertEquals(AppLockPatternMatch.NO_MATCH, repository.verifyPattern(wipePattern).getOrThrow())
            assertEquals(AppLockPatternMatch.UNLOCK, repository.verifyPattern(unlockPattern).getOrThrow())

            repository.saveWipePattern(wipePattern).getOrThrow()
            repository.removeUnlockPattern().getOrThrow()
            assertTrue(!repository.observeEnabled().first())
            assertTrue(!repository.observeConfiguration().first().hasWipePattern)
            assertEquals(null, repository.observeConfiguration().first().wipeAfterFailedAttempts)
            assertEquals(AppLockPatternMatch.NO_MATCH, repository.verifyPattern(wipePattern).getOrThrow())
        }

    @Test
    fun deletedOrAlteredSettingIsDetectedAsTampering() =
        runTest {
            val store = newTestDataStore()
            val settingsStorage = AppLockSettingsLocalDataSource(store, TestAppLockSettingsCipher())
            settingsStorage.setUnlockPattern("argon2id-v1:0011:2233")
            settingsStorage.setTimeout(AppLockTimeout.ONE_MINUTE.name)
            store.edit { removeString("security.app_lock_timeout") }

            assertFailsWith<AppLockSettingsTamperedException> {
                settingsStorage.observeIntegrity().first()
            }
        }

    @Test
    fun timeoutOfTheVersionBeforeThePatternLockIsTakenOverEncrypted() =
        runTest {
            val store = newTestDataStore()
            store.edit { putString("security.app_lock_timeout", "ONE_MINUTE") }
            val settingsStorage = AppLockSettingsLocalDataSource(store, TestAppLockSettingsCipher())

            assertEquals("ONE_MINUTE", settingsStorage.getTimeout())
            assertTrue(store.getString("security.app_lock_timeout")!!.startsWith(ENCRYPTED_VALUE_PREFIX))
            settingsStorage.observeIntegrity().first()
        }

    @Test
    fun patternWithoutManifestIsTampering() =
        runTest {
            val store = newTestDataStore()
            store.edit { putString("security.app_lock_unlock_pattern", "argon2id-v1:00:00") }
            val settingsStorage = AppLockSettingsLocalDataSource(store, TestAppLockSettingsCipher())

            assertFailsWith<AppLockSettingsTamperedException> { settingsStorage.observeIntegrity().first() }
        }

    @Test
    fun replacedDeviceLockIsReportedOnceAndOnlyWithoutPattern() =
        runTest {
            val store = newTestDataStore()
            store.edit { putBoolean("security.app_lock_enabled", true) }
            val repository = AppLockRepositoryImpl(
                appLockSettingsLocalDataSource = AppLockSettingsLocalDataSource(store, TestAppLockSettingsCipher()),
                appLockPatternHashDataSource = TestPatternHasher(),
                secureRandomGenerator = TestSecureRandomGenerator(),
                databaseKey = TestDatabaseKeyProtection()
            )

            assertTrue(repository.takeReplacedDeviceLockNotice().getOrThrow())
            assertFalse(repository.takeReplacedDeviceLockNotice().getOrThrow())
        }

    @Test
    fun wipeCheckRunsAlsoWithoutWipePattern() =
        runTest {
            val hasher = TestPatternHasher()
            val repository = AppLockRepositoryImpl(
                appLockSettingsLocalDataSource = AppLockSettingsLocalDataSource(newTestDataStore(), TestAppLockSettingsCipher()),
                appLockPatternHashDataSource = hasher,
                secureRandomGenerator = TestSecureRandomGenerator(),
                databaseKey = TestDatabaseKeyProtection()
            )
            repository.saveUnlockPattern(listOf(0, 1, 2, 5)).getOrThrow()
            hasher.calls = 0

            assertEquals(AppLockPatternMatch.NO_MATCH, repository.verifyPattern(listOf(0, 3, 6, 7)).getOrThrow())
            assertEquals(2, hasher.calls)
            hasher.calls = 0
            assertEquals(AppLockPatternMatch.UNLOCK, repository.verifyPattern(listOf(0, 1, 2, 5)).getOrThrow())
            assertEquals(2, hasher.calls)
        }

    @Test
    fun unlockPatternBindsTheDatabaseKeyAndOpensItAfterARestart() =
        runTest {
            val databaseKey = TestDatabaseKeyProtection()
            val repository = repositoryWith(databaseKey)
            val pattern = listOf(0, 1, 2, 5)

            repository.saveUnlockPattern(pattern).getOrThrow()
            assertEquals(listOf("unbind", "bind"), databaseKey.calls)

            databaseKey.restart()
            assertFalse(databaseKey.isUnlocked())
            assertFailsWith<IllegalStateException> {
                repository.unlockProtectedData(listOf(0, 3, 6, 7)).getOrThrow()
            }
            assertFalse(databaseKey.isUnlocked())
            repository.unlockProtectedData(pattern).getOrThrow()
            assertTrue(databaseKey.isUnlocked())
        }

    @Test
    fun unboundDatabaseKeyIsBoundAtTheNextUnlock() =
        runTest {
            val databaseKey = TestDatabaseKeyProtection()
            val repository = repositoryWith(databaseKey)

            repository.unlockProtectedData(listOf(0, 1, 2, 5)).getOrThrow()

            assertEquals(listOf("bind"), databaseKey.calls)
        }

    @Test
    fun removingTheUnlockPatternUnbindsTheDatabaseKeyFirst() =
        runTest {
            val databaseKey = TestDatabaseKeyProtection()
            val repository = repositoryWith(databaseKey)
            repository.saveUnlockPattern(listOf(0, 1, 2, 5)).getOrThrow()
            databaseKey.calls.clear()

            repository.removeUnlockPattern().getOrThrow()

            assertEquals(listOf("unbind"), databaseKey.calls)
            assertEquals(null, databaseKey.patternKeySalt())
        }

    private fun repositoryWith(databaseKey: TestDatabaseKeyProtection) =
        AppLockRepositoryImpl(
            appLockSettingsLocalDataSource = AppLockSettingsLocalDataSource(newTestDataStore(), TestAppLockSettingsCipher()),
            appLockPatternHashDataSource = TestPatternHasher(),
            secureRandomGenerator = TestSecureRandomGenerator(),
            databaseKey = databaseKey
        )
}

/** Keeps the bound pattern key in memory; [restart] forgets the opened key like a new process. */
private class TestDatabaseKeyProtection : DatabaseKeyProtection {
    val calls = mutableListOf<String>()
    private var salt: ByteArray? = null
    private var patternKey: ByteArray? = null
    private var unlocked = true

    fun restart() {
        unlocked = salt == null
    }

    override suspend fun patternKeySalt(): ByteArray? = salt

    override suspend fun isUnlocked(): Boolean = unlocked

    override suspend fun unlock(patternKey: ByteArray): Boolean {
        unlocked = unlocked || patternKey.contentEquals(this.patternKey)
        return unlocked
    }

    override suspend fun bindToPattern(patternKey: ByteArray, salt: ByteArray) {
        calls += "bind"
        this.patternKey = patternKey
        this.salt = salt
    }

    override suspend fun unbindFromPattern() {
        calls += "unbind"
        patternKey = null
        salt = null
    }

    override suspend fun erase() = Unit
}

private class TestPatternHasher : AppLockPatternHashDataSource {
    var calls = 0

    override suspend fun derive(encodedPattern: ByteArray, salt: ByteArray): ByteArray {
        calls += 1
        return MessageDigest.getInstance("SHA-256").digest(salt + encodedPattern)
    }
}

private class TestAppLockSettingsCipher(
    private var keyExists: Boolean = false
) : AppLockSettingsCipherDataSource {
    override suspend fun encrypt(plaintext: String, associatedData: String): String {
        keyExists = true
        return plaintext.encodeToByteArray().toHexString()
    }

    override suspend fun decrypt(ciphertext: String, associatedData: String): String =
        ciphertext.hexToByteArray().decodeToString()

    override suspend fun hasKey(): Boolean = keyExists

    override suspend fun deleteKey() {
        keyExists = false
    }
}

private class TestSecureRandomGenerator : SecureRandomGenerator {
    private var nextByte = 0

    override suspend fun generateBytes(size: Int): Result<ByteArray> =
        Result.success(ByteArray(size) { nextByte++.toByte() })
}

private fun newTestDataStore(): SparrowDataStore =
    createSparrowDataStore(
        Files.createTempDirectory("sparrow-app-lock-test")
            .resolve("preferences.preferences_pb")
            .toString()
    )
