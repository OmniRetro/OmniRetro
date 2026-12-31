package dev.neolao.omniretro.home.bedroom

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import dev.neolao.omniretro.cover.GameMedia
import dev.neolao.omniretro.cover.coverHue
import dev.neolao.omniretro.cover.coverUrl
import dev.neolao.omniretro.cover.possibleAddress
import dev.neolao.omniretro.cover.screenshotUrl
import dev.neolao.omniretro.home.GameUi
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.ui.COVER_RATIO
import dev.neolao.omniretro.ui.GameCover
import dev.neolao.omniretro.ui.isAbsent
import dev.neolao.omniretro.ui.rememberAnimationsOn
import kotlinx.coroutines.delay

private const val GLOW_SAMPLES = 8
private const val GLOW_SATURATION = 0.5f
private const val GLOW_VALUE = 0.6f

// Going through the games neither starts nor fetches the video of each one passed.
private const val FETCH_DELAY_MILLIS = 500L
private const val VIDEO_DELAY_MILLIS = 500L

/** A tall picture is seen whole; any other takes the whole screen, as a console of its days did. */
internal fun wholeOrStretched(ratio: Float): ContentScale {
    if (ratio < 1f) {
        return ContentScale.Fit
    }
    return ContentScale.FillBounds
}

/**
 * [game] being played: a picture of it, else its cover, then its video once it stays chosen for a second. No video plays when the animations of the phone
 * are off. [scaleOf] tells how a picture takes the screen from its width over its height, which [onRatio] gets; [onGlow]
 * gets the colour of the light it throws.
 */
@Composable
fun GamePicture(
    game: Game,
    ui: GameUi,
    sound: Boolean,
    scaleOf: (Float) -> ContentScale,
    onGlow: (Color) -> Unit,
    onRatio: (Float) -> Unit,
    writtenTitle: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        // The video in front tells the ratio, even when the still picture under it loads later.
        var moving by remember(game) { mutableStateOf(false) }
        val onStillRatio = { ratio: Float ->
            if (!moving) {
                onRatio(ratio)
            }
        }
        StillPicture(game, ui, scaleOf, onGlow, onStillRatio, writtenTitle)
        if (rememberAnimationsOn()) {
            MovingPicture(game, ui, sound, scaleOf) {
                moving = true
                onRatio(it)
            }
        }
    }
}

@Composable
private fun MovingPicture(
    game: Game,
    ui: GameUi,
    sound: Boolean,
    scaleOf: (Float) -> ContentScale,
    onRatio: (Float) -> Unit,
) {
    var settled by remember(game) { mutableStateOf(false) }
    var ratio by remember(game) { mutableFloatStateOf(0f) }
    LaunchedEffect(game) {
        delay(FETCH_DELAY_MILLIS)
        ui.fetch(GameMedia.Video, game)
        delay(VIDEO_DELAY_MILLIS)
        settled = true
    }
    val video = ui.fetchedOf(GameMedia.Video, game)
    val screenState by LocalLifecycleOwner.current.lifecycle.currentStateFlow
        .collectAsState()
    if (video == null || !settled || !screenState.isAtLeast(Lifecycle.State.RESUMED)) {
        return
    }
    var shape: Modifier = Modifier.fillMaxSize()
    if (ratio > 0f && scaleOf(ratio) == ContentScale.Fit) {
        shape = Modifier.aspectRatio(ratio)
    }
    GameVideo(
        video.file,
        sound,
        onShown = {
            ratio = it
            onRatio(it)
        },
        shape,
    )
}

/** The game being played, from libretro, else from ScreenScraper; its cover while there is neither. */
@Composable
private fun StillPicture(
    game: Game,
    ui: GameUi,
    scaleOf: (Float) -> ContentScale,
    onGlow: (Color) -> Unit,
    onRatio: (Float) -> Unit,
    writtenTitle: @Composable () -> Unit,
) {
    val address = remember(game) { ui.missing.possibleAddress(game.screenshotUrl()) }
    var failed by remember(game) { mutableStateOf(!ui.download || address == null) }
    val fetched = ui.fetchedOf(GameMedia.Screenshot, game)
    if (!failed && address != null) {
        PlayedPicture(address, scaleOf, onGlow, onRatio) { failure ->
            if (isAbsent(failure)) {
                ui.missing.add(address)
            }
            failed = true
        }
        return
    }
    if (fetched != null) {
        PlayedPicture(fetched.file, scaleOf, onGlow, onRatio, onFailure = {})
        return
    }
    var shape by remember(game) { mutableFloatStateOf(COVER_RATIO) }
    LaunchedEffect(game) {
        onGlow(Color.hsv(coverHue(game.title).toFloat(), GLOW_SATURATION, GLOW_VALUE))
        ui.fetch(GameMedia.Screenshot, game)
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        GameCover(
            game.title,
            game.coverUrl(),
            ui.download,
            ui.missing,
            RectangleShape,
            ui.keptCoverOf(game),
            ui.onMissingCoverOf(game),
            Modifier.aspectRatio(shape),
            onShape = { shape = it },
            writtenTitle,
        )
    }
}

/** The picture at [source], an address or a file. */
@Composable
private fun PlayedPicture(
    source: Any,
    scaleOf: (Float) -> ContentScale,
    onGlow: (Color) -> Unit,
    onRatio: (Float) -> Unit,
    onFailure: (Throwable) -> Unit,
) {
    val context = LocalContext.current
    // Its pixels are read for the glow, which a bitmap kept by the graphics chip does not allow.
    val request =
        remember(source) {
            ImageRequest
                .Builder(context)
                .data(source)
                .allowHardware(false)
                .build()
        }
    var scale by remember(source) { mutableStateOf(ContentScale.Fit) }
    AsyncImage(
        model = request,
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        contentScale = scale,
        onSuccess = { success ->
            val picture = success.result.drawable
            val ratio = picture.intrinsicWidth.toFloat() / maxOf(picture.intrinsicHeight, 1)
            scale = scaleOf(ratio)
            onRatio(ratio)
            val glow = glowOf(picture)
            if (glow != null) {
                onGlow(glow)
            }
        },
        onError = { onFailure(it.result.throwable) },
    )
}

private fun glowOf(picture: Drawable): Color? {
    if (picture !is BitmapDrawable) {
        return null
    }
    val small = Bitmap.createScaledBitmap(picture.bitmap, GLOW_SAMPLES, GLOW_SAMPLES, true)
    val pixels = IntArray(GLOW_SAMPLES * GLOW_SAMPLES)
    small.getPixels(pixels, 0, GLOW_SAMPLES, 0, 0, GLOW_SAMPLES, GLOW_SAMPLES)
    return glowOf(pixels)?.let { Color(it) }
}
