package com.cbgm.sparrow.feature.identity.device

import com.cbgm.sparrow.core.crypto.keychain.KeychainKeyCipher
import com.cbgm.sparrow.data.datastore.DeviceBoundPreferenceKeys
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import kotlin.io.encoding.Base64

/**
 * The iOS counterpart of AndroidPrivateKeyStorage, with the same entries in the data store: the private keys are kept
 * there only encrypted with a key that lives in the device-only Keychain ([KeychainKeyCipher]).
 */
class IosPrivateKeyStorage(
    private val dataStore: SparrowDataStore,
    private val cipher: KeychainKeyCipher = KeychainKeyCipher(service = KEYCHAIN_SERVICE)
) : PrivateKeyStorage,
    DeviceBoundPreferenceKeys {
    override val keyPrefixes: Set<String> = setOf(PREFIX)

    @OptIn(ExperimentalUnsignedTypes::class)
    override suspend fun saveIdentityPrivateKeys(
        encryptionPrivateKey: UByteArray,
        signingPrivateKey: UByteArray
    ) {
        val encryptionKey = encryptionPrivateKey.toByteArray()
        val signingKey = signingPrivateKey.toByteArray()
        try {
            val encryptedEncryptionKey = cipher.encrypt(encryptionKey, ENCRYPTION_PRIVATE_KEY_CIPHERTEXT.encodeToByteArray())
            val encryptedSigningKey = cipher.encrypt(signingKey, SIGNING_PRIVATE_KEY_CIPHERTEXT.encodeToByteArray())
            dataStore.edit {
                putString(ENCRYPTION_PRIVATE_KEY_CIPHERTEXT, Base64.encode(encryptedEncryptionKey.ciphertext))
                putString(ENCRYPTION_PRIVATE_KEY_NONCE, Base64.encode(encryptedEncryptionKey.nonce))
                putString(SIGNING_PRIVATE_KEY_CIPHERTEXT, Base64.encode(encryptedSigningKey.ciphertext))
                putString(SIGNING_PRIVATE_KEY_NONCE, Base64.encode(encryptedSigningKey.nonce))
            }
        } finally {
            encryptionKey.fill(0)
            signingKey.fill(0)
        }
    }

    override suspend fun hasAnyIdentityPrivateKeyMaterial(): Boolean =
        PRIVATE_KEY_ENTRIES.any { entry -> dataStore.containsString(entry) }

    override suspend fun privateKeyState(): PrivateKeyState =
        when (PRIVATE_KEY_ENTRIES.count { entry -> dataStore.containsString(entry) }) {
            0 -> PrivateKeyState.ABSENT
            PRIVATE_KEY_ENTRIES.size -> storedKeyState()
            else -> PrivateKeyState.PARTIAL
        }

    // A missing Keychain key or a ciphertext that does not open is lost for good; Keychain errors are thrown.
    @OptIn(ExperimentalUnsignedTypes::class)
    private suspend fun storedKeyState(): PrivateKeyState {
        val encryptionKey = loadEncryptionPrivateKey()
        val signingKey = loadSigningPrivateKey()
        encryptionKey?.fill(0U)
        signingKey?.fill(0U)
        return if (encryptionKey != null && signingKey != null) PrivateKeyState.AVAILABLE else PrivateKeyState.UNUSABLE
    }

    @OptIn(ExperimentalUnsignedTypes::class)
    override suspend fun loadEncryptionPrivateKey(): UByteArray? =
        loadPrivateKey(ciphertextKey = ENCRYPTION_PRIVATE_KEY_CIPHERTEXT, nonceKey = ENCRYPTION_PRIVATE_KEY_NONCE)

    @OptIn(ExperimentalUnsignedTypes::class)
    override suspend fun loadSigningPrivateKey(): UByteArray? =
        loadPrivateKey(ciphertextKey = SIGNING_PRIVATE_KEY_CIPHERTEXT, nonceKey = SIGNING_PRIVATE_KEY_NONCE)

    override suspend fun deleteIdentityPrivateKeys() {
        dataStore.edit { PRIVATE_KEY_ENTRIES.forEach(::removeString) }
        cipher.deleteKey()
    }

    override suspend fun discardWrappingKey() {
        cipher.deleteKey()
    }

    @OptIn(ExperimentalUnsignedTypes::class)
    private suspend fun loadPrivateKey(ciphertextKey: String, nonceKey: String): UByteArray? {
        val ciphertext = dataStore.getString(ciphertextKey)?.decodeBase64() ?: return null
        val nonce = dataStore.getString(nonceKey)?.decodeBase64() ?: return null
        val opened = cipher.decrypt(KeychainKeyCipher.Sealed(nonce = nonce, ciphertext = ciphertext), ciphertextKey.encodeToByteArray())
            ?: return null
        return opened.toUByteArray().also { opened.fill(0) }
    }

    private fun String.decodeBase64(): ByteArray? =
        try {
            Base64.decode(this)
        } catch (_: IllegalArgumentException) {
            null
        }

    private companion object {
        const val KEYCHAIN_SERVICE = "com.cbgm.sparrow.identity.v1"
        const val PREFIX = "identity.private."
        const val ENCRYPTION_PRIVATE_KEY_CIPHERTEXT = "${PREFIX}encryption_ciphertext"
        const val ENCRYPTION_PRIVATE_KEY_NONCE = "${PREFIX}encryption_iv"
        const val SIGNING_PRIVATE_KEY_CIPHERTEXT = "${PREFIX}signing_ciphertext"
        const val SIGNING_PRIVATE_KEY_NONCE = "${PREFIX}signing_iv"
        val PRIVATE_KEY_ENTRIES =
            listOf(
                ENCRYPTION_PRIVATE_KEY_CIPHERTEXT,
                ENCRYPTION_PRIVATE_KEY_NONCE,
                SIGNING_PRIVATE_KEY_CIPHERTEXT,
                SIGNING_PRIVATE_KEY_NONCE
            )
    }
}
