package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.feature.membership.crypto.GroupKeyStore
import com.cbgm.sparrow.protocol.backup.GroupKeyBackupSource
import com.cbgm.sparrow.protocol.backup.GroupKeyMaterial

/** Hands the group keys out of the device key store for a backup. */
internal class GroupKeyBackupDataSource(
    private val groupKeyStore: GroupKeyStore
) : GroupKeyBackupSource {
    override suspend fun exportKeys(): List<GroupKeyMaterial> = groupKeyStore.all()

    override suspend fun restoreKeys(keys: List<GroupKeyMaterial>) {
        keys.forEach { key -> groupKeyStore.save(groupId = key.groupId, epoch = key.epoch, groupKey = key.key) }
    }
}
