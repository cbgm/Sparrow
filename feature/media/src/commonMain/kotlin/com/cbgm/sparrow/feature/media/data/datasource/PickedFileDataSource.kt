package com.cbgm.sparrow.feature.media.data.datasource

import com.cbgm.sparrow.feature.media.data.model.PickedFileDto

/** Reads a file the user chose in the system file picker. */
internal interface PickedFileDataSource {
    suspend fun read(
        reference: String,
        maxByteSize: Long
    ): PickedFileDto
}
