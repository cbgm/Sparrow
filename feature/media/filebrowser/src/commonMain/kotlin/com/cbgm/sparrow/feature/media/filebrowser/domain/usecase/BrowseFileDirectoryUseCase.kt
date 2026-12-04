package com.cbgm.sparrow.feature.media.filebrowser.domain.usecase

import com.cbgm.sparrow.feature.media.filebrowser.domain.model.FileBrowserEntry
import com.cbgm.sparrow.feature.media.filebrowser.domain.repository.FileBrowserRepository

class BrowseFileDirectoryUseCase(
    private val repository: FileBrowserRepository
) {
    suspend operator fun invoke(reference: String): Result<List<FileBrowserEntry>> =
        repository.listDirectory(reference)
}
