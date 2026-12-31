package dev.neolao.omniretro.home.bedroom

import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File
import java.io.IOException

/**
 * Plays the video in [file] over and over. Nothing shows before its first picture, when [onShown] gets its width over its
 * height, nor when the phone cannot read it.
 */
@Composable
fun GameVideo(
    file: File,
    sound: Boolean,
    onShown: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shown by rememberUpdatedState(onShown)
    key(file, sound) {
        AndroidView(
            factory = { context ->
                TextureView(context).apply {
                    // Transparent until the first picture: the still one stays in sight.
                    isOpaque = false
                    surfaceTextureListener = VideoSurface(file, sound) { shown(it) }
                }
            },
            modifier = modifier,
        )
    }
}

private const val LOG_TAG = "OmniRetro"

private class VideoSurface(
    private val file: File,
    private val sound: Boolean,
    private val onShown: (Float) -> Unit,
) : TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var ratio = 0f
    private var told = false

    override fun onSurfaceTextureAvailable(
        texture: SurfaceTexture,
        width: Int,
        height: Int,
    ) {
        val started = MediaPlayer()
        player = started
        val target = Surface(texture)
        surface = target
        started.setSurface(target)
        started.setAudioAttributes(
            AudioAttributes
                .Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                .build(),
        )
        if (!sound) {
            started.setVolume(0f, 0f)
        }
        started.isLooping = true
        started.setOnVideoSizeChangedListener { _, videoWidth, videoHeight ->
            if (videoWidth > 0 && videoHeight > 0) {
                ratio = videoWidth.toFloat() / videoHeight
            }
        }
        started.setOnPreparedListener { it.start() }
        // Handled: the still picture stays.
        started.setOnErrorListener { _, what, extra ->
            Log.w(LOG_TAG, "Cannot play ${file.name}: $what, $extra")
            releasePlayer()
            true
        }
        try {
            started.setDataSource(file.path)
            started.prepareAsync()
        } catch (e: IOException) {
            giveUp(e)
        } catch (e: RuntimeException) {
            giveUp(e)
        }
    }

    override fun onSurfaceTextureSizeChanged(
        texture: SurfaceTexture,
        width: Int,
        height: Int,
    ) = Unit

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) {
        if (!told && ratio > 0f) {
            told = true
            onShown(ratio)
        }
    }

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        releasePlayer()
        surface?.release()
        surface = null
        return true
    }

    private fun giveUp(cause: Exception) {
        Log.w(LOG_TAG, "Cannot open ${file.name}", cause)
        releasePlayer()
    }

    private fun releasePlayer() {
        player?.release()
        player = null
    }
}
