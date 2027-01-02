package com.cbgm.sparrow.feature.media.device

import android.content.Context
import androidx.core.net.toUri
import com.cbgm.sparrow.feature.media.data.datasource.GalleryMediaDataSource
import com.cbgm.sparrow.feature.media.domain.model.GalleryMedia
import com.cbgm.sparrow.feature.media.domain.model.GalleryPickerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads a granted `content://` image or video URI. */
internal class AndroidGalleryMediaDataSource(
    private val context: Context
) : GalleryMediaDataSource {
    override suspend fun read(
        reference: String,
        config: GalleryPickerConfig
    ): GalleryMedia =
        withContext(Dispatchers.IO) {
            decodeGalleryMedia(context, reference.toUri(), config)
        }
}
