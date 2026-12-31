package dev.neolao.omniretro.cover

import dev.neolao.omniretro.library.GameKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.io.File

/**
 * The images and the videos of the games found on ScreenScraper, each kind in its folder of [filesDir] with its own queue; all share the
 * [gate] and the [memory]. [access] is null for a kind that is not to be asked by itself now, [hasOwn] tells an image the player
 * chose, which is never asked.
 */
class FetchedImages(
    private val filesDir: File,
    scope: CoroutineScope,
    access: (GameMedia) -> ScreenScraperAccess?,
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
            val kept = KeptImages(File(filesDir, image.folder), scope, image.extension)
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
            Source(kept, asker, ImageFetcher(scope, { access(image) }, asker))
        }

    /** The covers found since the process started, and the first problem met by any kind of image. */
    val status: Flow<FetchStatus> =
        combine(GameMedia.entries.map { sources.getValue(it).fetcher.status }) { statuses ->
            val byMedia = GameMedia.entries.zip(statuses).toMap()
            FetchStatus(worstOf(statuses.map { it.state }), byMedia.getValue(GameMedia.Cover).found)
        }

    /** How many images and videos are kept. */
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

    /** Deletes every image and video; false when one cannot be deleted. */
    suspend fun clear(): Boolean = sources.values.map { it.kept.clear() }.all { it }
}

/** A problem first, else work under way: what the player must know. */
private fun worstOf(states: List<FetchState>): FetchState {
    val problem = states.firstOrNull { it is FetchState.Problem }
    if (problem != null) {
        return problem
    }
    return states.firstOrNull { it is FetchState.Working } ?: states.first()
}
