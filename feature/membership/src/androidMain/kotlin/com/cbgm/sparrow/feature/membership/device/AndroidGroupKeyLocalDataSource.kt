package com.cbgm.sparrow.feature.membership.device

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.cbgm.sparrow.data.datastore.DeviceBoundPreferenceKeys
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import com.cbgm.sparrow.feature.membership.data.datasource.GroupKeyLocalDataSource
import com.cbgm.sparrow.feature.membership.domain.model.GroupKeyMaterial
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class AndroidGroupKeyLocalDataSource(
    private val dataStore: SparrowDataStore
) : GroupKeyLocalDataSource,
    DeviceBoundPreferenceKeys {
    override val keyPrefixes: Set<String> = setOf(ENTRY_PREFIX)

    private val keyStore =
        KeyStore.getInstance(ANDROID_KEYSTORE).apply {
            load(null)
        }

    override suspend fun save(
        groupId: String,
        epoch: Int,
        groupKey: ByteArray
    ) {
        requireGroupReference(groupId, epoch)
        require(groupKey.size == GROUP_KEY_SIZE) { "Group key must be $GROUP_KEY_SIZE bytes" }

        val storageId = storageId(groupId, epoch)
        val cipher =
            Cipher.getInstance(AES_GCM_TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, getOrCreateWrappingKey())
                updateAAD(storageId.encodeToByteArray())
            }
        val encrypted = cipher.doFinal(groupKey)
        dataStore.edit {
            putString(ciphertextKey(storageId), encrypted.toBase64())
            putString(ivKey(storageId), cipher.iv.toBase64())
        }
    }

    override suspend fun load(
        groupId: String,
        epoch: Int
    ): ByteArray? {
        requireGroupReference(groupId, epoch)
        val storageId = storageId(groupId, epoch)
        val encrypted = dataStore.getString(ciphertextKey(storageId)) ?: return null
        val iv = dataStore.getString(ivKey(storageId)) ?: return null
        val wrappingKey = getExistingWrappingKey() ?: return null
        val groupKey =
            Cipher
                .getInstance(AES_GCM_TRANSFORMATION)
                .apply {
                    init(
                        Cipher.DECRYPT_MODE,
                        wrappingKey,
                        GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv.fromBase64())
                    )
                    updateAAD(storageId.encodeToByteArray())
                }.doFinal(encrypted.fromBase64())
        check(groupKey.size == GROUP_KEY_SIZE) { "Stored group key has an invalid length" }
        return groupKey
    }

    override suspend fun deleteBefore(
        groupId: String,
        epoch: Int
    ) {
        requireGroupReference(groupId, epoch)
        val keys = dataStore.keys("$ENTRY_PREFIX$groupId:")
        dataStore.edit {
            keys
                .filter { key -> key.epochOrNull()?.let { storedEpoch -> storedEpoch < epoch } == true }
                .forEach(::removeString)
        }
    }

    override suspend fun deleteGroup(groupId: String) {
        require(groupId.isNotBlank()) { "Group ID must not be blank" }
        val keys = dataStore.keys("$ENTRY_PREFIX$groupId:")
        dataStore.edit { keys.forEach(::removeString) }
    }

    override suspend fun all(): List<GroupKeyMaterial> =
        dataStore.keys(ENTRY_PREFIX)
            .filter { key -> key.endsWith(CIPHERTEXT_SUFFIX) }
            .mapNotNull { key ->
                val reference = key.removePrefix(ENTRY_PREFIX).removeSuffix(CIPHERTEXT_SUFFIX)
                val groupId = reference.substringBeforeLast(':')
                val epoch = reference.substringAfterLast(':').toIntOrNull() ?: return@mapNotNull null
                load(groupId, epoch)?.let { groupKey -> GroupKeyMaterial(groupId = groupId, epoch = epoch, key = groupKey) }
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

    private fun requireGroupReference(
        groupId: String,
        epoch: Int
    ) {
        require(groupId.isNotBlank()) { "Group ID must not be blank" }
        require(epoch > 0) { "Group epoch must be positive" }
    }

    private fun storageId(groupId: String, epoch: Int): String = "$ENTRY_PREFIX$groupId:$epoch"

    private fun ciphertextKey(storageId: String): String = "$storageId$CIPHERTEXT_SUFFIX"

    private fun ivKey(storageId: String): String = "$storageId:iv"

    private fun String.epochOrNull(): Int? =
        removePrefix(ENTRY_PREFIX)
            .substringAfter(':', missingDelimiterValue = "")
            .substringBefore(':')
            .toIntOrNull()

    private fun ByteArray.toBase64(): String = Base64.encodeToString(this, Base64.NO_WRAP)

    private fun String.fromBase64(): ByteArray = Base64.decode(this, Base64.NO_WRAP)

    private companion object {
        const val WRAPPING_KEY_ALIAS = "sparrow_group_key_wrapping_key"
        const val ENTRY_PREFIX = "group.key."
        const val CIPHERTEXT_SUFFIX = ":ciphertext"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        const val WRAPPING_KEY_SIZE_BITS = 256
        const val GCM_TAG_LENGTH_BITS = 128
        const val GROUP_KEY_SIZE = 32
    }
}
