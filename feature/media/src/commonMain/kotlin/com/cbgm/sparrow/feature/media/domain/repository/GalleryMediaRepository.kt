package com.cbgm.sparrow.feature.media.domain.repository

import com.cbgm.sparrow.feature.media.domain.model.GalleryMedia
import com.cbgm.sparrow.feature.media.domain.model.GalleryPickerConfig

interface GalleryMediaRepository {
    /** The image or video behind [reference], normalized to [config] like a gallery pick. */
    suspend fun read(
        reference: String,
        config: GalleryPickerConfig
    ): Result<GalleryMedia>
}
