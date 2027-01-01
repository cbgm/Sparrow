package com.cbgm.sparrow.feature.media.data.mapper

import com.cbgm.sparrow.feature.media.data.dto.StoredMediaSelectionPathsDto
import com.cbgm.sparrow.feature.media.domain.model.StoredMediaSelectionPaths

internal fun StoredMediaSelectionPathsDto.toStoredMediaSelectionPaths(): StoredMediaSelectionPaths =
    StoredMediaSelectionPaths(localFilePath = localFilePath, thumbnailFilePath = thumbnailFilePath)
