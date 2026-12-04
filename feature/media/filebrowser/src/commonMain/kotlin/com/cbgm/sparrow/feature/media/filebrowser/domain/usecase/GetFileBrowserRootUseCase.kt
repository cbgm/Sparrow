package com.cbgm.sparrow.feature.media.filebrowser.domain.usecase

import com.cbgm.sparrow.feature.media.filebrowser.domain.model.FileBrowserDirectory
import com.cbgm.sparrow.feature.media.filebrowser.domain.repository.FileBrowserRepository

class GetFileBrowserRootUseCase(
    private val repository: FileBrowserRepository
) {
    suspend operator fun invoke(): Result<FileBrowserDirectory> = repository.getRootDirectory()
}
