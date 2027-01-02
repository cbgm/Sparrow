package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.feature.membership.domain.model.GroupKeyMaterial

internal interface GroupKeyLocalDataSource {
    suspend fun save(
        groupId: String,
        epoch: Int,
        groupKey: ByteArray
    )

    suspend fun load(
        groupId: String,
        epoch: Int
    ): ByteArray?

    suspend fun deleteBefore(
        groupId: String,
        epoch: Int
    )

    suspend fun deleteGroup(groupId: String)

    /** Every stored key, for a backup. */
    suspend fun all(): List<GroupKeyMaterial>
}
