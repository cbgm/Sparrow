package com.cbgm.sparrow.feature.identity.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.cbgm.sparrow.core.crypto.SodiumRuntime
import com.cbgm.sparrow.core.crypto.signature.SodiumDetachedSignatureCrypto
import com.cbgm.sparrow.core.crypto.transport.SodiumTransportMessageCipher
import com.cbgm.sparrow.data.datastore.createSparrowDataStore
import com.cbgm.sparrow.feature.identity.crypto.SodiumIdentityKeyGenerator
import com.cbgm.sparrow.feature.identity.data.datasource.LocalIdentityKeyDataSource
import com.cbgm.sparrow.feature.identity.data.datasource.SparrowDataStorePublicIdentityDataSource
import com.cbgm.sparrow.feature.identity.device.AndroidPrivateKeyStorage
import com.cbgm.sparrow.feature.identity.domain.model.IdentityStatus
import com.cbgm.sparrow.feature.identity.domain.model.PublicIdentity
import com.cbgm.sparrow.protocol.backup.BackupIdentityKeys
import com.cbgm.sparrow.protocol.backup.BackupRestoreSource
import com.cbgm.sparrow.protocol.backup.BackupStatus
import com.cbgm.sparrow.protocol.backup.BackupStatusSource
import com.cbgm.sparrow.protocol.identity.LocalIdentityUnavailableException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Android device tests for the complete identity repository flow.
 *
 * Unlike IdentityCryptoTest, this test does not test only
 * cryptographic key generation.
 *
 * It tests several real implementations together:
 *
 * - libsodium key generation
 * - Android Keystore-backed private-key protection
 * - persistent identity storage
 * - repository coordination
 */
class IdentityRepositoryImplTest {
    @OptIn(ExperimentalUnsignedTypes::class)
    @Test
    fun identityCanBeCreatedStoredAndLoaded(): Unit =
        runBlocking {
            /**
             * Initialize libsodium once through our central runtime.
             */
            SodiumRuntime.initialize().getOrThrow()

            /**
             * Obtain the Android application Context.
             *
             * Because this is an Android device test, this is a real
             * Android Context from the emulator or physical device.
             */
            val context = ApplicationProvider.getApplicationContext<Context>()

            /**
             * Create the real Android storage implementations.
             */
            val dataStore = createTestDataStore(context)
            val privateKeyStorage = AndroidPrivateKeyStorage(dataStore = dataStore)

            val publicIdentityDataSource = SparrowDataStorePublicIdentityDataSource(dataStore = dataStore)

            /**
             * Start with a clean state.
             *
             * Device-test data can survive between test executions,
             * so tests should never assume storage is empty.
             */
            privateKeyStorage.deleteIdentityPrivateKeys()

            publicIdentityDataSource.delete()

            try {
                /**
                 * Build the real repository.
                 *
                 * No fake crypto.
                 * No fake storage.
                 */
                val keyDataSource = LocalIdentityKeyDataSource(privateKeyStorage, publicIdentityDataSource)
                val repository =
                    IdentityRepositoryImpl(
                        identityKeyGenerator = SodiumIdentityKeyGenerator(),
                        signatureCrypto = SodiumDetachedSignatureCrypto(),
                        transportCipher = SodiumTransportMessageCipher(),
                        privateKeyStorage = privateKeyStorage,
                        publicIdentityDataSource = publicIdentityDataSource,
                        backupStatus = NoBackupStatus,
                        backupRestore = NoBackupRestore,
                        keyDataSource = keyDataSource
                    )

                /**
                 * Before creation, no complete identity should exist.
                 */
                val existsBeforeCreation =
                    repository
                        .hasIdentity()
                        .getOrThrow()

                assertFalse(
                    existsBeforeCreation,
                    "Identity should not exist before creation"
                )

                // A push-token worker may request this before onboarding finishes.
                // It must be able to distinguish "not created yet" from real failures.
                assertIs<LocalIdentityUnavailableException>(
                    keyDataSource.getSigningPublicKey().exceptionOrNull()
                )

                /**
                 * Create a completely new identity.
                 */
                val createdIdentity = repository.createIdentity().getOrThrow()

                /**
                 * Verify that public key material was returned.
                 */
                assertTrue(
                    createdIdentity.encryptionPublicKey.isNotEmpty(),
                    "Created encryption public key must not be empty"
                )

                assertTrue(
                    createdIdentity.signingPublicKey.isNotEmpty(),
                    "Created signing public key must not be empty"
                )
                assertContentEquals(
                    createdIdentity.signingPublicKey,
                    keyDataSource.getSigningPublicKey().getOrThrow(),
                    "Once onboarding creates the identity, the public-key provider must succeed"
                )

                /**
                 * After creation, both public and private identity
                 * storage should exist.
                 */
                val existsAfterCreation = repository.hasIdentity().getOrThrow()

                assertTrue(
                    existsAfterCreation,
                    "Identity should exist after creation"
                )

                /**
                 * Load the public identity through the repository.
                 */
                val loadedIdentity = repository.getIdentity().getOrThrow()

                assertNotNull(
                    loadedIdentity,
                    "Loaded public identity must not be null"
                )

                /**
                 * The stored public identity must exactly match
                 * the identity returned during creation.
                 */
                assertContentEquals(
                    createdIdentity.encryptionPublicKey,
                    loadedIdentity.encryptionPublicKey,
                    "Loaded encryption public key must match created key"
                )

                assertContentEquals(
                    createdIdentity.signingPublicKey,
                    loadedIdentity.signingPublicKey,
                    "Loaded signing public key must match created key"
                )

                /**
                 * Verify that protected private keys can also be
                 * recovered through the private storage abstraction.
                 *
                 * We do not expose these through IdentityRepository.
                 */
                val loadedEncryptionPrivateKey =
                    privateKeyStorage.loadEncryptionPrivateKey()

                val loadedSigningPrivateKey = privateKeyStorage.loadSigningPrivateKey()

                assertNotNull(
                    loadedEncryptionPrivateKey,
                    "Encryption private key must exist after creation"
                )

                assertNotNull(
                    loadedSigningPrivateKey,
                    "Signing private key must exist after creation"
                )
            } finally {
                /**
                 * Always remove test identity data.
                 *
                 * This runs even if an assertion fails.
                 */
                privateKeyStorage.deleteIdentityPrivateKeys()

                publicIdentityDataSource.delete()
            }
        }

    @OptIn(ExperimentalUnsignedTypes::class)
    @Test
    fun creatingIdentityTwiceDoesNotReplaceExistingIdentity() =
        runBlocking {
            /**
             * Initialize libsodium through our shared runtime.
             */
            SodiumRuntime.initialize().getOrThrow()

            val context = ApplicationProvider.getApplicationContext<Context>()

            val dataStore = createTestDataStore(context)
            val privateKeyStorage = AndroidPrivateKeyStorage(dataStore = dataStore)

            val publicIdentityDataSource = SparrowDataStorePublicIdentityDataSource(dataStore = dataStore)

            /**
             * Start from a clean state.
             */
            privateKeyStorage.deleteIdentityPrivateKeys()

            publicIdentityDataSource.delete()

            try {
                val repository =
                    IdentityRepositoryImpl(
                        identityKeyGenerator = SodiumIdentityKeyGenerator(),
                        signatureCrypto = SodiumDetachedSignatureCrypto(),
                        transportCipher = SodiumTransportMessageCipher(),
                        privateKeyStorage = privateKeyStorage,
                        publicIdentityDataSource = publicIdentityDataSource,
                        backupStatus = NoBackupStatus,
                        backupRestore = NoBackupRestore
                    )

                /**
                 * First creation should succeed.
                 */
                val firstIdentity = repository.createIdentity().getOrThrow()

                /**
                 * Save copies of the original private keys.
                 *
                 * We need copies because later we want to verify that
                 * a failed second creation did not replace them.
                 */
                val firstEncryptionPrivateKey =
                    privateKeyStorage
                        .loadEncryptionPrivateKey()
                        ?.copyOf()

                val firstSigningPrivateKey =
                    privateKeyStorage
                        .loadSigningPrivateKey()
                        ?.copyOf()

                assertNotNull(
                    firstEncryptionPrivateKey,
                    "First encryption private key must exist"
                )

                assertNotNull(
                    firstSigningPrivateKey,
                    "First signing private key must exist"
                )

                /**
                 * Second creation must fail.
                 */
                val secondCreationResult = repository.createIdentity()

                assertTrue(
                    secondCreationResult.isFailure,
                    "Creating an identity twice must fail"
                )

                /**
                 * Load the public identity again.
                 */
                val identityAfterSecondAttempt = repository.getIdentity().getOrThrow()

                assertNotNull(
                    identityAfterSecondAttempt,
                    "Original identity must still exist"
                )

                /**
                 * Verify public keys were not replaced.
                 */
                assertContentEquals(
                    firstIdentity.encryptionPublicKey,
                    identityAfterSecondAttempt.encryptionPublicKey,
                    "Encryption public key must not change"
                )

                assertContentEquals(
                    firstIdentity.signingPublicKey,
                    identityAfterSecondAttempt.signingPublicKey,
                    "Signing public key must not change"
                )

                /**
                 * Load private keys after the failed second attempt.
                 */
                val encryptionPrivateKeyAfterSecondAttempt =
                    privateKeyStorage
                        .loadEncryptionPrivateKey()

                val signingPrivateKeyAfterSecondAttempt =
                    privateKeyStorage
                        .loadSigningPrivateKey()

                assertNotNull(
                    encryptionPrivateKeyAfterSecondAttempt,
                    "Encryption private key must still exist"
                )

                assertNotNull(
                    signingPrivateKeyAfterSecondAttempt,
                    "Signing private key must still exist"
                )

                /**
                 * Verify private keys were not replaced.
                 */
                assertContentEquals(
                    firstEncryptionPrivateKey,
                    encryptionPrivateKeyAfterSecondAttempt,
                    "Encryption private key must not change"
                )

                assertContentEquals(
                    firstSigningPrivateKey,
                    signingPrivateKeyAfterSecondAttempt,
                    "Signing private key must not change"
                )
            } finally {
                /**
                 * Always clean up test data.
                 */
                privateKeyStorage.deleteIdentityPrivateKeys()

                publicIdentityDataSource.delete()
            }
        }

    @OptIn(ExperimentalUnsignedTypes::class)
    @Test
    fun mismatchedSigningPublicAndPrivateKeysAreIncomplete() =
        runBlocking {
            SodiumRuntime.initialize().getOrThrow()

            val context = ApplicationProvider.getApplicationContext<Context>()
            val dataStore = createTestDataStore(context)
            val privateKeyStorage = AndroidPrivateKeyStorage(dataStore = dataStore)
            val publicIdentityDataSource = SparrowDataStorePublicIdentityDataSource(dataStore = dataStore)

            privateKeyStorage.deleteIdentityPrivateKeys()
            publicIdentityDataSource.delete()

            try {
                val keyGenerator = SodiumIdentityKeyGenerator()
                val privateIdentity = keyGenerator.generate().getOrThrow()
                val unrelatedPublicIdentity = keyGenerator.generate().getOrThrow()

                privateKeyStorage
                    .saveIdentityPrivateKeys(
                        encryptionPrivateKey = privateIdentity.encryptionPrivateKey,
                        signingPrivateKey = privateIdentity.signingPrivateKey
                    )

                publicIdentityDataSource
                    .save(
                        PublicIdentity(
                            encryptionPublicKey = unrelatedPublicIdentity.encryptionPublicKey.toByteArray(),
                            signingPublicKey = unrelatedPublicIdentity.signingPublicKey.toByteArray()
                        )
                    )

                val repository =
                    IdentityRepositoryImpl(
                        identityKeyGenerator = keyGenerator,
                        signatureCrypto = SodiumDetachedSignatureCrypto(),
                        transportCipher = SodiumTransportMessageCipher(),
                        privateKeyStorage = privateKeyStorage,
                        publicIdentityDataSource = publicIdentityDataSource,
                        backupStatus = NoBackupStatus,
                        backupRestore = NoBackupRestore
                    )

                val status = repository.getStatus().getOrThrow()

                assertTrue(
                    status == IdentityStatus.INCOMPLETE,
                    "A public identity that does not match the stored private signing key must be incomplete"
                )
            } finally {
                privateKeyStorage.deleteIdentityPrivateKeys()
                publicIdentityDataSource.delete()
            }
        }

    private fun createTestDataStore(context: Context) =
        createSparrowDataStore(
            filePath =
                context.filesDir
                    .resolve("identity-test-${System.nanoTime()}.preferences_pb")
                    .absolutePath
        )
}

private object NoBackupStatus : BackupStatusSource {
    override fun observeLastBackup(): Flow<BackupStatus?> = flowOf(null)
}

private object NoBackupRestore : BackupRestoreSource {
    override suspend fun readIdentityKeys(document: String, password: CharArray): BackupIdentityKeys =
        throw UnsupportedOperationException()
}
