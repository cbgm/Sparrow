package com.cbgm.sparrow.feature.media.data.datasource

import com.cbgm.sparrow.feature.media.data.model.StoredMediaSelectionPathsDto

internal interface MediaSelectionFileDataSource {
    suspend fun save(id: String, bytes: ByteArray, previewBytes: ByteArray?): StoredMediaSelectionPathsDto

    suspend fun read(localFilePath: String): ByteArray

    suspend fun delete(localFilePath: String)

    suspend fun exists(localFilePath: String): Boolean

    /** Deletes copies left behind for a long time, except [keepPaths]. */
    suspend fun deleteStale(keepPaths: Set<String>)
}
