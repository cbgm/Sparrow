package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.feature.messaging.data.dto.CachedNodeDirectoryDto

internal interface NodeDirectoryCacheDataSource {
    suspend fun read(): CachedNodeDirectoryDto?

    suspend fun write(directory: CachedNodeDirectoryDto)
}
