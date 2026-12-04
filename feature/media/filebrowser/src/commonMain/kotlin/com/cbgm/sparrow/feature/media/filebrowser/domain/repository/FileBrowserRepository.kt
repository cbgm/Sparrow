package com.cbgm.sparrow.feature.media.filebrowser.domain.repository

import com.cbgm.sparrow.feature.media.domain.model.PickedFile
import com.cbgm.sparrow.feature.media.filebrowser.domain.model.FileBrowserDirectory
import com.cbgm.sparrow.feature.media.filebrowser.domain.model.FileBrowserEntry

interface FileBrowserRepository {
    fun hasFileAccess(): Result<Boolean>

    suspend fun setRootDirectory(reference: String): Result<Unit>

    suspend fun getRootDirectory(): Result<FileBrowserDirectory>

    suspend fun listDirectory(reference: String): Result<List<FileBrowserEntry>>

    suspend fun readFile(reference: String, maxByteSize: Long): Result<PickedFile>
}
