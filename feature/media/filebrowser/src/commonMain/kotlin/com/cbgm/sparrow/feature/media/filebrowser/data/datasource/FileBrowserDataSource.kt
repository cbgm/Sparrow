package com.cbgm.sparrow.feature.media.filebrowser.data.datasource

import com.cbgm.sparrow.feature.media.data.model.PickedFileDto
import com.cbgm.sparrow.feature.media.filebrowser.data.model.FileBrowserDirectoryDto
import com.cbgm.sparrow.feature.media.filebrowser.data.model.FileBrowserEntryDto

interface FileBrowserDataSource {
    fun hasFileAccess(): Boolean

    suspend fun setRootDirectory(reference: String)

    suspend fun getRootDirectory(): FileBrowserDirectoryDto

    suspend fun listDirectory(reference: String): List<FileBrowserEntryDto>

    suspend fun readFile(reference: String, maxByteSize: Long): PickedFileDto
}
