package com.cbgm.sparrow.protocol.backup

/** The key of one group epoch. Sensitive: wipe [key] after use. */
class GroupKeyMaterial(
    val groupId: String,
    val epoch: Int,
    val key: ByteArray
)

/** The stored group keys, for a backup. They are locked to this device's key store otherwise. */
interface GroupKeyBackupSource {
    suspend fun exportKeys(): List<GroupKeyMaterial>

    /** Stores the keys of a backup in this device's key store. */
    suspend fun restoreKeys(keys: List<GroupKeyMaterial>)
}
