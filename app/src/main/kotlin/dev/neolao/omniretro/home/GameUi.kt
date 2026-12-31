package dev.neolao.omniretro.home

import dev.neolao.omniretro.cover.GameMedia
import dev.neolao.omniretro.cover.KeptImage
import dev.neolao.omniretro.cover.MissingCovers
import dev.neolao.omniretro.cover.keptCoverOf
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.GameKey
import dev.neolao.omniretro.library.key

/** What opened the menu of a game: a long press or tap, a key (Y on a gamepad, MENU on a remote), or a hold on OK. */
enum class MenuOpener { Touch, Key, HoldOk }

/** The menu of [game] that is open, and what opened it. */
data class OpenedMenu(
    val game: Game,
    val opener: MenuOpener,
)

/** What every game card and row needs besides the game: its star state, its cover options and kept covers and its three actions: launch, star, menu. */
class GameUi(
    private val favorites: Set<GameKey>,
    val download: Boolean,
    val missing: MissingCovers,
    private val customCovers: Map<GameKey, KeptImage>,
    private val fetched: Map<GameMedia, Map<GameKey, KeptImage>>,
    private val fetchImage: ((GameMedia, GameKey) -> Unit)?,
    val onLaunch: (Game) -> Unit,
    val onToggleFavorite: (Game) -> Unit,
    val onMenu: (Game, MenuOpener) -> Unit,
) {
    fun isFavorite(game: Game): Boolean = game.key in favorites

    /** The player's own cover, else the one fetched from ScreenScraper unless covers are off. */
    fun keptCoverOf(game: Game): KeptImage? =
        keptCoverOf(customCovers[game.key], fetchedOf(GameMedia.Cover, game), download)

    /** The [image] of [game] fetched from ScreenScraper; null when there is none, or when covers are off. */
    fun fetchedOf(
        image: GameMedia,
        game: Game,
    ): KeptImage? {
        if (!download) {
            return null
        }
        return fetched.getValue(image)[game.key]
    }

    /** What to do when libretro has no art of [game]; null when no other source is wanted. */
    fun onMissingCoverOf(game: Game): (() -> Unit)? {
        if (fetchImage == null) {
            return null
        }
        return { fetchImage.invoke(GameMedia.Cover, game.key) }
    }

    /** Asks ScreenScraper for the [image] of [game], unless the player keeps it from asking by itself. */
    fun fetch(
        image: GameMedia,
        game: Game,
    ) {
        fetchImage?.invoke(image, game.key)
    }
}
