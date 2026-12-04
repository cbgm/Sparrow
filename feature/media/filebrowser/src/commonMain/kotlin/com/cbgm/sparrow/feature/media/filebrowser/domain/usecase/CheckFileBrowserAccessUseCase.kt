package com.cbgm.sparrow.feature.media.filebrowser.domain.usecase

import com.cbgm.sparrow.feature.media.filebrowser.domain.repository.FileBrowserRepository

class CheckFileBrowserAccessUseCase(
    private val repository: FileBrowserRepository
) {
    operator fun invoke(): Result<Boolean> = repository.hasFileAccess()
}
