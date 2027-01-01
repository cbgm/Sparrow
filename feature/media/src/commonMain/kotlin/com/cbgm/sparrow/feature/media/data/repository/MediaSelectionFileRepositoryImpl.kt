package com.cbgm.sparrow.feature.media.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.media.data.datasource.MediaSelectionFileDataSource
import com.cbgm.sparrow.feature.media.data.mapper.toStoredMediaSelectionPaths
import com.cbgm.sparrow.feature.media.domain.model.StoredMediaSelectionPaths
import com.cbgm.sparrow.feature.media.domain.repository.MediaSelectionFileRepository

internal class MediaSelectionFileRepositoryImpl(
    private val dataSource: MediaSelectionFileDataSource
) : MediaSelectionFileRepository {
    override suspend fun save(
        id: String,
        bytes: ByteArray,
        previewBytes: ByteArray?
    ): Result<StoredMediaSelectionPaths> =
        safeSuspendCall { dataSource.save(id, bytes, previewBytes).toStoredMediaSelectionPaths() }

    override suspend fun read(localFilePath: String): Result<ByteArray> =
        safeSuspendCall { dataSource.read(localFilePath) }

    override suspend fun delete(localFilePath: String): Result<Unit> =
        safeSuspendCall { dataSource.delete(localFilePath) }

    override suspend fun exists(localFilePath: String): Result<Boolean> =
        safeSuspendCall { dataSource.exists(localFilePath) }

    override suspend fun deleteStale(keepPaths: Set<String>): Result<Unit> =
        safeSuspendCall { dataSource.deleteStale(keepPaths) }
}
