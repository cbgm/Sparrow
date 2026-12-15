package com.cbgm.sparrow.feature.avatar.presentation

import androidx.compose.ui.graphics.ImageBitmap
import com.cbgm.sparrow.feature.avatar.domain.model.AvatarImage
import com.cbgm.sparrow.feature.avatar.domain.model.AvatarTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

/**
 * Decoded avatar pictures for the whole app, one per target, so a list showing the same avatar many times decodes it
 * once. A new picture (other change time) replaces the old one.
 */
internal object DecodedAvatarCache {
    private val mutex = Mutex()
    private val entries = mutableMapOf<AvatarTarget, Pair<Long, ImageBitmap?>>()

    suspend fun decode(target: AvatarTarget, avatar: AvatarImage): ImageBitmap? {
        mutex.withLock { entries[target] }
            ?.takeIf { (changedAt, _) -> changedAt == avatar.changedAtEpochMilliseconds }
            ?.let { (_, image) -> return image }

        val image = avatar.bytes?.let { bytes -> withContext(Dispatchers.Default) { bytes.decodeToImageBitmap() } }
        mutex.withLock { entries[target] = avatar.changedAtEpochMilliseconds to image }
        return image
    }
}
