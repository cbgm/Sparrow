package com.cbgm.sparrow.feature.media.filebrowser.data.mapper

import com.cbgm.sparrow.feature.media.filebrowser.data.model.FileBrowserDirectoryDto
import com.cbgm.sparrow.feature.media.filebrowser.data.model.FileBrowserEntryDto
import com.cbgm.sparrow.feature.media.filebrowser.domain.model.FileBrowserDirectory
import com.cbgm.sparrow.feature.media.filebrowser.domain.model.FileBrowserEntry

internal fun FileBrowserDirectoryDto.toFileBrowserDirectory(): FileBrowserDirectory =
    FileBrowserDirectory(
        reference = reference,
        displayName = displayName
    )

internal fun FileBrowserEntryDto.toFileBrowserEntry(): FileBrowserEntry =
    FileBrowserEntry(
        reference = reference,
        sourceReference = sourceReference,
        displayName = displayName,
        isDirectory = isDirectory,
        byteSize = byteSize,
        mimeType = mimeType
    )
