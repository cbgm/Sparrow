package com.cbgm.sparrow.feature.media.device

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.UIKitView
import com.cbgm.sparrow.core.util.coroutines.ioDispatcher
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.media.presentation.model.VisualMediaUi
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import org.koin.compose.koinInject
import platform.AVFoundation.AVLayerVideoGravityResizeAspect
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerLayer
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.CoreGraphics.CGRect
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSURL
import platform.UIKit.UIColor
import platform.UIKit.UIView

@Composable
internal actual fun VideoThumbnail(media: VisualMediaUi, localFilePath: String?, modifier: Modifier, contentScale: ContentScale) {
    MediaImage(
        data = null,
        localFilePath = media.thumbnailFilePath,
        cacheKey = "media-thumbnail:${media.id}",
        contentDescription = null,
        modifier = modifier,
        contentScale = contentScale
    )
}

/**
 * AVPlayer reads only a file by its address, so the encrypted video is decrypted into a short-lived copy first (see
 * DecryptedFileCopies), named with the extension AVPlayer recognizes; the copy is deleted when the player leaves.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun VideoPlayer(media: VisualMediaUi, localFilePath: String?, isActive: Boolean, modifier: Modifier) {
    val fileSystem = koinInject<FileSystem>()
    val copy by produceState<Path?>(initialValue = null, localFilePath) {
        val path = localFilePath ?: return@produceState
        val name = "${media.id}.${fileExtensionFor(media.mimeType) ?: DEFAULT_VIDEO_EXTENSION}"
        val created = withContext(ioDispatcher) {
            safeCall(logFailure = false) { DecryptedFileCopies.create(fileSystem, path.toPath(), name) }
                .onFailure { error -> SparrowLog.error("VideoPlayer", "The video could not be decrypted", error) }
                .getOrNull()
        }
        value = created
        awaitDispose { created?.let(DecryptedFileCopies::delete) }
    }
    val file = copy
    if (file != null) {
        VideoPlayerContent(media, NSURL.fileURLWithPath(file.toString()), isActive, modifier)
    } else {
        Box(modifier = modifier.fillMaxSize().background(Color.Black))
    }
}

private const val DEFAULT_VIDEO_EXTENSION = "mp4"

@OptIn(ExperimentalForeignApi::class)
@Composable
private fun VideoPlayerContent(
    media: VisualMediaUi,
    url: NSURL,
    isActive: Boolean,
    modifier: Modifier
) {
    val player = remember(media.id, url) { AVPlayer(uRL = url) }

    UIKitView(
        factory = {
            VideoView(
                frame = CGRectZero.readValue(),
                player = player
            )
        },
        modifier = modifier.fillMaxSize(),
        update = { view ->
            if (isActive) {
                view.play()
            } else {
                view.pause()
            }
        },
        onRelease = VideoView::release
    )
}

@OptIn(ExperimentalForeignApi::class)
private class VideoView(
    frame: CValue<CGRect>,
    private val player: AVPlayer
) : UIView(frame = frame) {
    private val playerLayer =
        AVPlayerLayer().apply {
            this.player = this@VideoView.player
            videoGravity = AVLayerVideoGravityResizeAspect
        }

    init {
        backgroundColor = UIColor.blackColor
        layer.addSublayer(playerLayer)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        playerLayer.setFrame(bounds)
    }

    fun play() {
        player.play()
    }

    fun pause() {
        player.pause()
    }

    fun release() {
        player.pause()
        playerLayer.player = null
    }
}
