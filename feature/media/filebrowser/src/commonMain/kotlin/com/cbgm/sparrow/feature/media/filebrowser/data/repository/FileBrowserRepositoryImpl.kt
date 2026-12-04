package com.cbgm.sparrow.feature.media.filebrowser.data.repository

import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.media.data.mapper.toPickedFile
import com.cbgm.sparrow.feature.media.domain.model.PickedFile
import com.cbgm.sparrow.feature.media.filebrowser.data.datasource.FileBrowserDataSource
import com.cbgm.sparrow.feature.media.filebrowser.data.mapper.toFileBrowserDirectory
import com.cbgm.sparrow.feature.media.filebrowser.data.mapper.toFileBrowserEntry
import com.cbgm.sparrow.feature.media.filebrowser.domain.model.FileBrowserDirectory
import com.cbgm.sparrow.feature.media.filebrowser.domain.model.FileBrowserEntry
import com.cbgm.sparrow.feature.media.filebrowser.domain.repository.FileBrowserRepository

class FileBrowserRepositoryImpl(
    private val dataSource: FileBrowserDataSource
) : FileBrowserRepository {
    override fun hasFileAccess(): Result<Boolean> =
        safeCall { dataSource.hasFileAccess() }

    override suspend fun setRootDirectory(reference: String): Result<Unit> =
        safeSuspendCall { dataSource.setRootDirectory(reference) }

    override suspend fun getRootDirectory(): Result<FileBrowserDirectory> =
        safeSuspendCall { dataSource.getRootDirectory().toFileBrowserDirectory() }

    override suspend fun listDirectory(reference: String): Result<List<FileBrowserEntry>> =
        safeSuspendCall {
            dataSource.listDirectory(reference).map { entry -> entry.toFileBrowserEntry() }
        }

    override suspend fun readFile(reference: String, maxByteSize: Long): Result<PickedFile> =
        safeSuspendCall { dataSource.readFile(reference, maxByteSize).toPickedFile() }
}
