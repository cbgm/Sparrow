package com.cbgm.sparrow.feature.identity.device

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import com.cbgm.sparrow.protocol.backup.DeviceBoundPreferenceSource
import java.security.KeyStore
import java.security.UnrecoverableEntryException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class AndroidPrivateKeyStorage(
    private val dataStore: SparrowDataStore
) : PrivateKeyStorage,
    DeviceBoundPreferenceSource {
    override val keyPrefixes: Set<String> = setOf(PREFIX)

    private val keyStore: KeyStore =
        KeyStore.getInstance(ANDROID_KEYSTORE).apply {
            load(null)
        }

    @OptIn(ExperimentalUnsignedTypes::class)
    override suspend fun saveIdentityPrivateKeys(
        encryptionPrivateKey: UByteArray,
        signingPrivateKey: UByteArray
    ) {
        val wrappingKey = getOrCreateWrappingKey()
        val encryptedEncryptionKey = encrypt(encryptionPrivateKey.toByteArray(), wrappingKey)
        val encryptedSigningKey = encrypt(signingPrivateKey.toByteArray(), wrappingKey)

        dataStore.edit {
            putString(ENCRYPTION_PRIVATE_KEY_CIPHERTEXT, encryptedEncryptionKey.cipherText.toBase64())
            putString(ENCRYPTION_PRIVATE_KEY_IV, encryptedEncryptionKey.iv.toBase64())
            putString(SIGNING_PRIVATE_KEY_CIPHERTEXT, encryptedSigningKey.cipherText.toBase64())
            putString(SIGNING_PRIVATE_KEY_IV, encryptedSigningKey.iv.toBase64())
        }
    }

    override suspend fun hasAnyIdentityPrivateKeyMaterial(): Boolean =
        dataStore.containsString(ENCRYPTION_PRIVATE_KEY_CIPHERTEXT) ||
            dataStore.containsString(ENCRYPTION_PRIVATE_KEY_IV) ||
            dataStore.containsString(SIGNING_PRIVATE_KEY_CIPHERTEXT) ||
            dataStore.containsString(SIGNING_PRIVATE_KEY_IV)

    override suspend fun privateKeyState(): PrivateKeyState =
        when (PRIVATE_KEY_ENTRIES.count { entry -> dataStore.containsString(entry) }) {
            0 -> PrivateKeyState.ABSENT
            PRIVATE_KEY_ENTRIES.size -> storedKeyState()
            else -> PrivateKeyState.PARTIAL
        }

    // Only errors that can never go away count as unusable; anything else is thrown so startup tries again.
    @OptIn(ExperimentalUnsignedTypes::class)
    private suspend fun storedKeyState(): PrivateKeyState =
        try {
            val decrypted =
                getExistingWrappingKey() != null &&
                    loadEncryptionPrivateKey() != null &&
                    loadSigningPrivateKey() != null
            if (decrypted) PrivateKeyState.AVAILABLE else PrivateKeyState.UNUSABLE
        } catch (error: Exception) {
            if (error.isPermanentKeyLoss()) PrivateKeyState.UNUSABLE else throw error
        }

    private fun Exception.isPermanentKeyLoss(): Boolean =
        this is KeyPermanentlyInvalidatedException ||
            this is AEADBadTagException ||
            this is UnrecoverableEntryException ||
            this is IllegalArgumentException

    @OptIn(ExperimentalUnsignedTypes::class)
    override suspend fun loadEncryptionPrivateKey(): UByteArray? =
        loadPrivateKey(
            cipherTextKey = ENCRYPTION_PRIVATE_KEY_CIPHERTEXT,
            ivKey = ENCRYPTION_PRIVATE_KEY_IV
        )

    @OptIn(ExperimentalUnsignedTypes::class)
    override suspend fun loadSigningPrivateKey(): UByteArray? =
        loadPrivateKey(
            cipherTextKey = SIGNING_PRIVATE_KEY_CIPHERTEXT,
            ivKey = SIGNING_PRIVATE_KEY_IV
        )

    override suspend fun deleteIdentityPrivateKeys() {
        dataStore.edit {
            removeString(ENCRYPTION_PRIVATE_KEY_CIPHERTEXT)
            removeString(ENCRYPTION_PRIVATE_KEY_IV)
            removeString(SIGNING_PRIVATE_KEY_CIPHERTEXT)
            removeString(SIGNING_PRIVATE_KEY_IV)
        }
        if (keyStore.containsAlias(WRAPPING_KEY_ALIAS)) {
            keyStore.deleteEntry(WRAPPING_KEY_ALIAS)
        }
    }

    override suspend fun discardWrappingKey() {
        keyStore.deleteEntry(WRAPPING_KEY_ALIAS)
    }

    @OptIn(ExperimentalUnsignedTypes::class)
    private suspend fun loadPrivateKey(
        cipherTextKey: String,
        ivKey: String
    ): UByteArray? {
        val cipherText = dataStore.getString(cipherTextKey)?.fromBase64() ?: return null
        val iv = dataStore.getString(ivKey)?.fromBase64() ?: return null
        val wrappingKey = getExistingWrappingKey() ?: return null
        return decrypt(cipherText, iv, wrappingKey).toUByteArray()
    }

    private fun getOrCreateWrappingKey(): SecretKey =
        getExistingWrappingKey()
            ?: KeyGenerator
                .getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
                .apply {
                    init(
                        KeyGenParameterSpec
                            .Builder(
                                WRAPPING_KEY_ALIAS,
                                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                            ).setKeySize(WRAPPING_KEY_SIZE_BITS)
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                            .build()
                    )
                }.generateKey()

    private fun getExistingWrappingKey(): SecretKey? =
        (keyStore.getEntry(WRAPPING_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey

    private fun encrypt(
        plainData: ByteArray,
        wrappingKey: SecretKey
    ): EncryptedBlob {
        val cipher =
            Cipher.getInstance(AES_GCM_TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, wrappingKey)
            }
        return EncryptedBlob(
            cipherText = cipher.doFinal(plainData),
            iv = cipher.iv
        )
    }

    private fun decrypt(
        cipherText: ByteArray,
        iv: ByteArray,
        wrappingKey: SecretKey
    ): ByteArray =
        Cipher
            .getInstance(AES_GCM_TRANSFORMATION)
            .apply {
                init(
                    Cipher.DECRYPT_MODE,
                    wrappingKey,
                    GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
                )
            }.doFinal(cipherText)

    private fun ByteArray.toBase64(): String = Base64.encodeToString(this, Base64.NO_WRAP)

    private fun String.fromBase64(): ByteArray = Base64.decode(this, Base64.NO_WRAP)

    private data class EncryptedBlob(
        val cipherText: ByteArray,
        val iv: ByteArray
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as EncryptedBlob

            if (!cipherText.contentEquals(other.cipherText)) return false
            if (!iv.contentEquals(other.iv)) return false

            return true
        }

        override fun hashCode(): Int {
            var result = cipherText.contentHashCode()
            result = 31 * result + iv.contentHashCode()
            return result
        }
    }

    private companion object {
        const val PREFIX = "identity.private."
        const val ENCRYPTION_PRIVATE_KEY_CIPHERTEXT = "${PREFIX}encryption_ciphertext"
        const val ENCRYPTION_PRIVATE_KEY_IV = "${PREFIX}encryption_iv"
        const val SIGNING_PRIVATE_KEY_CIPHERTEXT = "${PREFIX}signing_ciphertext"
        const val SIGNING_PRIVATE_KEY_IV = "${PREFIX}signing_iv"
        val PRIVATE_KEY_ENTRIES =
            listOf(
                ENCRYPTION_PRIVATE_KEY_CIPHERTEXT,
                ENCRYPTION_PRIVATE_KEY_IV,
                SIGNING_PRIVATE_KEY_CIPHERTEXT,
                SIGNING_PRIVATE_KEY_IV
            )
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val WRAPPING_KEY_ALIAS = "sparrow_identity_wrapping_key"
        const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        const val WRAPPING_KEY_SIZE_BITS = 256
        const val GCM_TAG_LENGTH_BITS = 128
    }
}
