package com.cbgm.sparrow.feature.media.filebrowser.data.model

internal data class FileBrowserEntryDto(
    val reference: String,
    val sourceReference: String?,
    val displayName: String,
    val isDirectory: Boolean,
    val byteSize: Long?,
    val mimeType: String?
)
