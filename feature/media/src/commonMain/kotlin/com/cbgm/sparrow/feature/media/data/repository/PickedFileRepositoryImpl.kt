package com.cbgm.sparrow.feature.media.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.media.data.datasource.PickedFileDataSource
import com.cbgm.sparrow.feature.media.data.mapper.toPickedFile
import com.cbgm.sparrow.feature.media.domain.model.PickedFile
import com.cbgm.sparrow.feature.media.domain.repository.PickedFileRepository

internal class PickedFileRepositoryImpl(
    private val dataSource: PickedFileDataSource
) : PickedFileRepository {
    override suspend fun read(
        reference: String,
        maxByteSize: Long
    ): Result<PickedFile> = safeSuspendCall { dataSource.read(reference, maxByteSize).toPickedFile() }
}
