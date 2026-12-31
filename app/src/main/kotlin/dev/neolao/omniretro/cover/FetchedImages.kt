package dev.neolao.omniretro.cover

import dev.neolao.omniretro.library.GameKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.io.File

/**
 * The images and the videos of the games found on ScreenScraper, each kind in its folder of [filesDir] with its own queue; all share the
 * [gate] and the [memory]. [access] is null when nothing is to be asked by itself, [hasOwn] tells an image the player
 * chose, which is never asked.
 */
class FetchedImages(
    private val filesDir: File,
    scope: CoroutineScope,
    access: () -> ScreenScraperAccess?,
    hasOwn: suspend (GameMedia, GameKey) -> Boolean,
    lookup: suspend (ScreenScraperAccess, String, Long) -> ScreenScraperResult,
    download: suspend (GameMedia, String) -> ImageResult,
    gate: RequestGate,
    memory: LookupMemory,
) {
    private class Source(
        val kept: KeptImages,
        val asker: ImageAsker,
        val fetcher: ImageFetcher,
    )

    private val sources =
        GameMedia.entries.associateWith { image ->
            val kept = KeptImages(File(filesDir, folderOf(image)), scope, extensionOf(image))
            val asker =
                ImageAsker(
                    image,
                    isKept = { hasOwn(image, it) || kept.has(it) },
                    lookup,
                    download = { download(image, it) },
                    store = kept::set,
                    gate,
                    memory,
                )
            Source(kept, asker, ImageFetcher(scope, access, asker))
        }

    /** The covers found since the process started, and the first problem met by any kind of image. */
    val status: Flow<FetchStatus> =
        combine(GameMedia.entries.map { sources.getValue(it).fetcher.status }) { statuses ->
            val states = statuses.map { it.state }
            val state = states.firstOrNull { it is FetchState.Problem } ?: states.maxBy { it is FetchState.Working }
            FetchStatus(state, statuses[GameMedia.Cover.ordinal].found)
        }

    /** How many images are kept. */
    val count: Flow<Int> =
        combine(sources.values.map { it.kept.byGame }) { kept -> kept.sumOf { it.size } }

    fun kept(image: GameMedia): KeptImages = sources.getValue(image).kept

    fun asker(image: GameMedia): ImageAsker = sources.getValue(image).asker

    fun request(
        image: GameMedia,
        key: GameKey,
    ) = sources.getValue(image).fetcher.request(key)

    fun resume() = sources.values.forEach { it.fetcher.resume() }

    fun startOver() = sources.values.forEach { it.fetcher.startOver() }

    /** Deletes every image; false when one cannot be deleted. */
    suspend fun clear(): Boolean = sources.values.map { it.kept.clear() }.all { it }
}

private fun folderOf(image: GameMedia): String =
    when (image) {
        GameMedia.Cover -> "fetched-covers"
        GameMedia.Screenshot -> "fetched-screenshots"
        GameMedia.Video -> "fetched-videos"
    }

private fun extensionOf(image: GameMedia): String {
    if (image == GameMedia.Video) {
        return "mp4"
    }
    return IMAGE_EXTENSION
}
