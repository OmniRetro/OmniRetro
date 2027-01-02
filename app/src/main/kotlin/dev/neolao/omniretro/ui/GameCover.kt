package dev.neolao.omniretro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.network.HttpException
import coil.request.ImageRequest
import dev.neolao.omniretro.cover.KeptImage
import dev.neolao.omniretro.cover.LibretroCover
import dev.neolao.omniretro.cover.MissingCovers
import dev.neolao.omniretro.cover.coverHue
import dev.neolao.omniretro.cover.coverInitials
import dev.neolao.omniretro.cover.libretroCoverOf
import dev.neolao.omniretro.cover.possibleAddress

/** Whether an image failed to load because libretro has none, rather than for a passing reason. */
fun isAbsent(failure: Throwable): Boolean =
    failure is HttpException && libretroCoverOf(failure.response.code) == LibretroCover.Absent

/** The width over the height of a cover. */
const val COVER_RATIO = 3f / 4f

/** What the image loader reads for a [kept] image. A replaced one keeps its file name: its change is in the cache key, so it is read again. */
@Composable
fun rememberRequest(kept: KeptImage): ImageRequest {
    val context = LocalContext.current
    return remember(kept) {
        ImageRequest
            .Builder(context)
            .data(kept.file)
            .memoryCacheKey("${kept.file.path}:${kept.changedAt}")
            .build()
    }
}

private const val PLACEHOLDER_SATURATION = 0.5f
private const val PLACEHOLDER_VALUE = 0.55f

/**
 * The box art of a game over its placeholder ([placeholder], on a colour of its title; it is told whether there is no art, or none that can be read now). A [kept] cover, a file of this
 * device, is shown whatever [download] says. Otherwise the art at [url] is fetched only when [download] is on and not already
 * known missing; a failed fetch leaves the placeholder, and [onMissing] is called when there is no such art at all. It is clipped to [shape] with a
 * 1 dp outline. [onShape] gets the width over the height of the art once it is read. The row title labels it.
 */
@Composable
fun GameCover(
    title: String,
    url: String?,
    download: Boolean,
    missing: MissingCovers,
    shape: Shape,
    kept: KeptImage?,
    onMissing: (() -> Unit)?,
    modifier: Modifier,
    onShape: (Float) -> Unit,
    placeholder: @Composable (coverless: Boolean) -> Unit,
) {
    val color = remember(title) { Color.hsv(coverHue(title).toFloat(), PLACEHOLDER_SATURATION, PLACEHOLDER_VALUE) }
    var unread by remember(url, kept) { mutableStateOf(false) }
    var notFound by remember(url) { mutableStateOf(missing.possibleAddress(url) == null) }
    if (onMissing != null) {
        LaunchedEffect(notFound, kept == null) {
            if (notFound && kept == null) {
                onMissing()
            }
        }
    }
    val onRead = { image: AsyncImagePainter.State.Success ->
        val size = image.painter.intrinsicSize
        if (size.isSpecified && size.height > 0) {
            onShape(size.width / size.height)
        }
    }
    val isFetched = download && !notFound
    val hasCover = kept != null || (isFetched && url != null)
    val frame = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier.clip(shape).background(color).border(1.dp, frame, shape),
        contentAlignment = Alignment.Center,
    ) {
        placeholder(!hasCover || unread)
        if (kept != null) {
            AsyncImage(
                model = rememberRequest(kept),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
                onSuccess = onRead,
                onError = { unread = true },
            )
        } else if (isFetched && url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
                onSuccess = onRead,
                onError = {
                    unread = true
                    val failure = it.result.throwable
                    if (isAbsent(failure)) {
                        missing.add(url)
                        notFound = true
                    }
                },
            )
        }
    }
}

/** The initials of [title], on the placeholder of its cover. */
@Composable
fun CoverInitials(title: String) {
    Text(remember(title) { coverInitials(title) }, color = Color.White)
}
