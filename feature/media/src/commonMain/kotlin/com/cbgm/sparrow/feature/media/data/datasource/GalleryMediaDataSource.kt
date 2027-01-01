package com.cbgm.sparrow.feature.media.data.datasource

import com.cbgm.sparrow.feature.media.domain.model.GalleryMedia
import com.cbgm.sparrow.feature.media.domain.model.GalleryPickerConfig

/** Reads an image or video another app handed over, normalized like a gallery pick. */
internal interface GalleryMediaDataSource {
    suspend fun read(
        reference: String,
        config: GalleryPickerConfig
    ): GalleryMedia
}
