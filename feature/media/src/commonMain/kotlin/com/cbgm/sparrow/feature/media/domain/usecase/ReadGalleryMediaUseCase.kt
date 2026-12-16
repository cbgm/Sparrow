package com.cbgm.sparrow.feature.media.domain.usecase

import com.cbgm.sparrow.feature.media.domain.model.GalleryMedia
import com.cbgm.sparrow.feature.media.domain.model.GalleryPickerConfig
import com.cbgm.sparrow.feature.media.domain.repository.GalleryMediaRepository

class ReadGalleryMediaUseCase(
    private val repository: GalleryMediaRepository
) {
    suspend operator fun invoke(
        reference: String,
        config: GalleryPickerConfig
    ): Result<GalleryMedia> = repository.read(reference, config)
}
