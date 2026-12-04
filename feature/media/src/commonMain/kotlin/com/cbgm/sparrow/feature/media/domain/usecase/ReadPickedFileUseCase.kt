package com.cbgm.sparrow.feature.media.domain.usecase

import com.cbgm.sparrow.feature.media.domain.model.PickedFile
import com.cbgm.sparrow.feature.media.domain.repository.PickedFileRepository

class ReadPickedFileUseCase(
    private val repository: PickedFileRepository
) {
    suspend operator fun invoke(
        reference: String,
        maxByteSize: Long
    ): Result<PickedFile> = repository.read(reference, maxByteSize)
}
