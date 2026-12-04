package com.cbgm.sparrow.feature.media.filebrowser.domain.usecase

import com.cbgm.sparrow.feature.media.filebrowser.domain.repository.FileBrowserRepository

class SetFileBrowserRootUseCase(
    private val repository: FileBrowserRepository
) {
    suspend operator fun invoke(reference: String): Result<Unit> =
        repository.setRootDirectory(reference)
}
