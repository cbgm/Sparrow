package com.cbgm.sparrow.feature.linkpreview.data.mapper

import com.cbgm.sparrow.data.database.entity.LinkPreviewEntity
import com.cbgm.sparrow.feature.linkpreview.data.model.LinkPreviewDto
import com.cbgm.sparrow.feature.linkpreview.domain.model.LinkPreview

internal fun LinkPreviewDto.toDomain(): LinkPreview =
    LinkPreview(
        url = url,
        title = title,
        description = description,
        siteName = siteName,
        imageBytes = imageBytes
    )

internal fun LinkPreviewDto.toEntity(): LinkPreviewEntity =
    LinkPreviewEntity(
        url = url,
        title = title,
        description = description,
        siteName = siteName,
        imageBytes = imageBytes
    )

internal fun LinkPreviewEntity.toDomain(): LinkPreview =
    LinkPreview(
        url = url,
        title = title,
        description = description,
        siteName = siteName,
        imageBytes = imageBytes
    )
