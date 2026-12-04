package com.cbgm.sparrow.feature.media.domain.repository

import com.cbgm.sparrow.feature.media.domain.model.PickedFile

interface PickedFileRepository {
    /** The file the user chose in the system file picker, refused when it is larger than [maxByteSize]. */
    suspend fun read(
        reference: String,
        maxByteSize: Long
    ): Result<PickedFile>
}
