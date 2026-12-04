package com.cbgm.sparrow.feature.media.filebrowser.domain.usecase

import com.cbgm.sparrow.feature.media.domain.model.PickedFile
import com.cbgm.sparrow.feature.media.filebrowser.domain.repository.FileBrowserRepository

class ReadFileBrowserEntryUseCase(
    private val repository: FileBrowserRepository
) {
    suspend operator fun invoke(reference: String, maxByteSize: Long): Result<PickedFile> =
        repository.readFile(reference, maxByteSize)
}
