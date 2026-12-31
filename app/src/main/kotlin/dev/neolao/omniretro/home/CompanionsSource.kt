package dev.neolao.omniretro.home

import android.net.Uri
import dev.neolao.omniretro.companion.CompanionAnswer
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.update.Version
import kotlinx.coroutines.flow.StateFlow

/** The companion beside a game; [name] and [author] are empty when it does not say them, and it is not [isReadable] when its description is damaged. */
data class CompanionCard(
    val name: String,
    val author: String,
    val isReadable: Boolean,
    /** Null when it does not say it. */
    val version: Version? = null,
    /** Whether OmniRetro knows where to look for a newer version. */
    val isFollowed: Boolean = false,
)

/** Why a newer companion was not installed; the old one is still there. */
enum class CompanionFailure {
    NotDownloaded,
    Unusable,
    NeedsNewerApp,
    OtherFolder,
    NoWriteAccess,
    NotWritten,

    /** The companion beside the game is no longer the one the update was found for. */
    Changed,
}

/** Where the installation of a newer companion is. */
sealed interface CompanionInstall {
    /** The player must pick [romFolder] again to let the app write in it. */
    data class FolderNeeded(
        val romFolder: Uri,
    ) : CompanionInstall

    data object Running : CompanionInstall

    data class Done(
        val version: Version,
    ) : CompanionInstall

    data class Failed(
        val reason: CompanionFailure,
        /** The page where the player finds the companion, null when it is not known. */
        val page: String?,
    ) : CompanionInstall
}

/** The companions beside the games, and the installation of their newer versions, one at a time. */
interface CompanionsSource {
    val install: StateFlow<CompanionInstall?>

    /** Null without a companion. */
    suspend fun cardOf(game: Game): CompanionCard?

    /** The newer version of the companion of [game], looked for at most once a day; null when none is known. */
    suspend fun look(game: Game): Version?

    /** Looks for a newer version now. */
    suspend fun ask(game: Game): CompanionAnswer

    /** Whether a newer version than the one beside [game] is known; asks nothing on the network. */
    suspend fun hasNewer(game: Game): Boolean

    fun startInstall(game: Game)

    /** The answer to [CompanionInstall.FolderNeeded]; null when the player picked no folder. */
    fun folderPicked(tree: Uri?)

    fun dismissInstall()
}
