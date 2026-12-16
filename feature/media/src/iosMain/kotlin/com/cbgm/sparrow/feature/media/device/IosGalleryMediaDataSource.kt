package com.cbgm.sparrow.feature.media.device

import com.cbgm.sparrow.feature.media.data.datasource.GalleryMediaDataSource
import com.cbgm.sparrow.feature.media.domain.model.GalleryMedia
import com.cbgm.sparrow.feature.media.domain.model.GalleryPickerConfig

/** iOS has no share target yet, so nothing hands media over by reference. */
class IosGalleryMediaDataSource : GalleryMediaDataSource {
    override suspend fun read(
        reference: String,
        config: GalleryPickerConfig
    ): GalleryMedia = error("Shared media is not supported on iOS")
}
