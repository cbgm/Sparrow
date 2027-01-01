package com.cbgm.sparrow.feature.membership.device

import com.cbgm.sparrow.core.crypto.keychain.KeychainKeyCipher
import com.cbgm.sparrow.data.datastore.DeviceBoundPreferenceKeys
import com.cbgm.sparrow.data.datastore.SparrowDataStore
import com.cbgm.sparrow.feature.membership.data.datasource.GroupKeyLocalDataSource
import com.cbgm.sparrow.feature.membership.domain.model.GroupKeyMaterial
import kotlin.io.encoding.Base64

/**
 * The iOS counterpart of AndroidGroupKeyLocalDataSource, with the same entries in the data store: every group key is kept there
 * only encrypted with a key that lives in the device-only Keychain ([KeychainKeyCipher]).
 */
internal class IosGroupKeyLocalDataSource(
    private val dataStore: SparrowDataStore,
    private val cipher: KeychainKeyCipher = KeychainKeyCipher(service = KEYCHAIN_SERVICE)
) : GroupKeyLocalDataSource,
    DeviceBoundPreferenceKeys {
    override val keyPrefixes: Set<String> = setOf(ENTRY_PREFIX)

    override suspend fun save(
        groupId: String,
        epoch: Int,
        groupKey: ByteArray
    ) {
        requireGroupReference(groupId, epoch)
        require(groupKey.size == GROUP_KEY_SIZE) { "Group key must be $GROUP_KEY_SIZE bytes" }

        val storageId = storageId(groupId, epoch)
        val sealed = cipher.encrypt(groupKey, storageId.encodeToByteArray())
        dataStore.edit {
            putString(ciphertextKey(storageId), Base64.encode(sealed.ciphertext))
            putString(nonceKey(storageId), Base64.encode(sealed.nonce))
        }
    }

    override suspend fun load(
        groupId: String,
        epoch: Int
    ): ByteArray? {
        requireGroupReference(groupId, epoch)
        val storageId = storageId(groupId, epoch)
        val ciphertext = dataStore.getString(ciphertextKey(storageId)) ?: return null
        val nonce = dataStore.getString(nonceKey(storageId)) ?: return null
        val sealed = KeychainKeyCipher.Sealed(nonce = Base64.decode(nonce), ciphertext = Base64.decode(ciphertext))
        val groupKey = cipher.decrypt(sealed, storageId.encodeToByteArray()) ?: return null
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

    private fun requireGroupReference(
        groupId: String,
        epoch: Int
    ) {
        require(groupId.isNotBlank()) { "Group ID must not be blank" }
        require(epoch > 0) { "Group epoch must be positive" }
    }

    private fun storageId(groupId: String, epoch: Int): String = "$ENTRY_PREFIX$groupId:$epoch"

    private fun ciphertextKey(storageId: String): String = "$storageId$CIPHERTEXT_SUFFIX"

    private fun nonceKey(storageId: String): String = "$storageId:iv"

    private fun String.epochOrNull(): Int? =
        removePrefix(ENTRY_PREFIX)
            .substringAfter(':', missingDelimiterValue = "")
            .substringBefore(':')
            .toIntOrNull()

    private companion object {
        const val KEYCHAIN_SERVICE = "com.cbgm.sparrow.group-keys.v1"
        const val ENTRY_PREFIX = "group.key."
        const val CIPHERTEXT_SUFFIX = ":ciphertext"
        const val GROUP_KEY_SIZE = 32
    }
}
