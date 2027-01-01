package com.cbgm.sparrow.feature.media.data.repository

import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.media.data.datasource.GalleryMediaDataSource
import com.cbgm.sparrow.feature.media.domain.model.GalleryMedia
import com.cbgm.sparrow.feature.media.domain.model.GalleryPickerConfig
import com.cbgm.sparrow.feature.media.domain.repository.GalleryMediaRepository

internal class GalleryMediaRepositoryImpl(
    private val dataSource: GalleryMediaDataSource
) : GalleryMediaRepository {
    override suspend fun read(
        reference: String,
        config: GalleryPickerConfig
    ): Result<GalleryMedia> = safeSuspendCall { dataSource.read(reference, config) }
}
