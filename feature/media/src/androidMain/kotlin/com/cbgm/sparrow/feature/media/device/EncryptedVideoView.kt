package com.cbgm.sparrow.feature.media.device

import android.annotation.SuppressLint
import android.content.Context
import android.media.MediaDataSource
import android.media.MediaPlayer
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.MediaController
import com.cbgm.sparrow.core.util.result.safeCall
import okio.FileHandle
import okio.FileSystem
import okio.Path.Companion.toPath

/**
 * Plays a video file through [fileSystem], so encrypted files are decrypted while they stream; nothing is written
 * in plain form. Replaces `VideoView`, which only accepts a plain path or URI.
 */
@SuppressLint("ViewConstructor")
internal class EncryptedVideoView(
    context: Context,
    private val fileSystem: FileSystem
) : SurfaceView(context),
    SurfaceHolder.Callback,
    MediaController.MediaPlayerControl {
    private var path: String? = null
    private var player: MediaPlayer? = null
    private var prepared = false
    private var naturalWidth = 0
    private var naturalHeight = 0
    private var controller: MediaController? = null
    var onPrepared: (MediaPlayer) -> Unit = {}
    var onError: () -> Unit = {}

    init {
        holder.addCallback(this)
    }

    fun setMediaController(mediaController: MediaController) {
        controller = mediaController.apply {
            setMediaPlayer(this@EncryptedVideoView)
            setAnchorView(this@EncryptedVideoView)
        }
    }

    fun setVideoPath(videoPath: String) {
        path = videoPath
        open()
    }

    fun stopPlayback() {
        release()
        path = null
    }

    override fun surfaceCreated(holder: SurfaceHolder) = open()

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

    override fun surfaceDestroyed(holder: SurfaceHolder) = release()

    // Like VideoView: a touch toggles the controls but is not taken, so the pager around the video still swipes.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN && prepared) {
            controller?.let { if (it.isShowing) it.hide() else it.show() }
        }
        return false
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = getDefaultSize(naturalWidth, widthMeasureSpec)
        val height = getDefaultSize(naturalHeight, heightMeasureSpec)
        if (naturalWidth <= 0 || naturalHeight <= 0) {
            setMeasuredDimension(width, height)
            return
        }
        // Fit the whole video into the available space, keeping its aspect ratio.
        if (naturalWidth.toLong() * height > width.toLong() * naturalHeight) {
            setMeasuredDimension(width, (width.toLong() * naturalHeight / naturalWidth).toInt())
        } else {
            setMeasuredDimension((height.toLong() * naturalWidth / naturalHeight).toInt(), height)
        }
    }

    private fun open() {
        val videoPath = path ?: return
        if (!holder.surface.isValid) return
        release()
        val handle = safeCall(logFailure = false) { fileSystem.openReadOnly(videoPath.toPath()) }.getOrElse {
            onError()
            return
        }
        player =
            MediaPlayer().apply {
                setOnPreparedListener { mediaPlayer ->
                    prepared = true
                    onPrepared(mediaPlayer)
                }
                setOnVideoSizeChangedListener { _, width, height ->
                    naturalWidth = width
                    naturalHeight = height
                    requestLayout()
                }
                setOnErrorListener { _, _, _ ->
                    onError()
                    true
                }
                safeCall(logFailure = false) {
                    setDataSource(FileHandleMediaDataSource(handle))
                    setDisplay(holder)
                    prepareAsync()
                }.onFailure {
                    handle.close()
                    onError()
                }
            }
    }

    private fun release() {
        prepared = false
        controller?.hide()
        player?.release()
        player = null
    }

    override fun start() {
        if (prepared) player?.start()
    }

    override fun pause() {
        if (prepared) player?.pause()
    }

    override fun getDuration(): Int = if (prepared) player?.duration ?: 0 else 0

    override fun getCurrentPosition(): Int = if (prepared) player?.currentPosition ?: 0 else 0

    override fun seekTo(position: Int) {
        if (prepared) player?.seekTo(position)
    }

    override fun isPlaying(): Boolean = prepared && player?.isPlaying == true

    override fun getBufferPercentage(): Int = FULLY_BUFFERED

    override fun canPause(): Boolean = true

    override fun canSeekBackward(): Boolean = true

    override fun canSeekForward(): Boolean = true

    override fun getAudioSessionId(): Int = player?.audioSessionId ?: 0

    private companion object {
        const val FULLY_BUFFERED = 100
    }
}

/** Random access to a file handle for media players; the player releases it with [close]. */
internal class FileHandleMediaDataSource(
    private val handle: FileHandle
) : MediaDataSource() {
    @Synchronized
    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int =
        if (size == 0) 0 else handle.read(position, buffer, offset, size)

    @Synchronized
    override fun getSize(): Long = handle.size()

    @Synchronized
    override fun close() = handle.close()
}
