package com.cbgm.sparrow.feature.media.data.mapper

import com.cbgm.sparrow.feature.media.data.model.PickedFileDto
import com.cbgm.sparrow.feature.media.domain.model.PickedFile

internal fun PickedFileDto.toPickedFile(): PickedFile =
    PickedFile(
        sourceReference = sourceReference,
        displayName = displayName,
        mimeType = mimeType,
        bytes = bytes
    )
