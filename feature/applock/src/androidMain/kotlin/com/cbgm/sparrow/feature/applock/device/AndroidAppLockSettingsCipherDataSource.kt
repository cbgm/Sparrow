package com.cbgm.sparrow.feature.applock.device

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.cbgm.sparrow.core.util.extensions.hexToByteArray
import com.cbgm.sparrow.core.util.extensions.toHexString
import com.cbgm.sparrow.feature.applock.data.datasource.AppLockSettingsCipherDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-256-GCM with a key that never leaves the Android Keystore. */
internal class AndroidAppLockSettingsCipherDataSource : AppLockSettingsCipherDataSource {
    override suspend fun encrypt(plaintext: String, associatedData: String): String =
        withContext(Dispatchers.IO) {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, existingKey() ?: generateKey())
            cipher.updateAAD(associatedData.encodeToByteArray())
            val plaintextBytes = plaintext.encodeToByteArray()
            val ciphertext = try {
                cipher.doFinal(plaintextBytes)
            } finally {
                plaintextBytes.fill(0)
            }
            require(cipher.iv.size == IV_SIZE) { "Android Keystore returned an invalid AES-GCM IV" }
            (cipher.iv + ciphertext).toHexString()
        }

    override suspend fun decrypt(ciphertext: String, associatedData: String): String =
        withContext(Dispatchers.IO) {
            val encryptedBytes = ciphertext.hexToByteArray()
            require(encryptedBytes.size > IV_SIZE + TAG_SIZE) { "Stored App Lock ciphertext is invalid" }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                requireNotNull(existingKey()) { "App Lock encryption key is missing" },
                GCMParameterSpec(TAG_SIZE * 8, encryptedBytes.copyOfRange(0, IV_SIZE))
            )
            cipher.updateAAD(associatedData.encodeToByteArray())
            val plaintext = try {
                cipher.doFinal(encryptedBytes.copyOfRange(IV_SIZE, encryptedBytes.size))
            } finally {
                encryptedBytes.fill(0)
            }
            try {
                plaintext.decodeToString()
            } finally {
                plaintext.fill(0)
            }
        }

    override suspend fun hasKey(): Boolean = withContext(Dispatchers.IO) {
        existingKey() != null
    }

    override suspend fun deleteKey() {
        withContext(Dispatchers.IO) {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            keyStore.deleteEntry(KEY_ALIAS)
        }
    }

    private fun existingKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun generateKey(): SecretKey =
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setKeySize(256)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build()
            )
            generateKey()
        }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "com.cbgm.sparrow.applock.settings.v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_SIZE = 16
    }
}
