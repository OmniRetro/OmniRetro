package dev.neolao.omniretro.home

import android.net.Uri
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.rom.CiaKind
import dev.neolao.omniretro.save.CiaInstall
import dev.neolao.omniretro.save.InstalledContent
import kotlinx.coroutines.flow.StateFlow

/** What the Updates and DLC screen tells after an installation or a removal, each with its next step in the text. */
sealed interface AddOnsNotice {
    data class Added(
        val kind: CiaKind,
        val replaced: Boolean,
    ) : AddOnsNotice

    data class Removed(
        val kind: CiaKind,
    ) : AddOnsNotice

    data object Encrypted : AddOnsNotice

    data object AnotherGame : AddOnsNotice

    data object IsGame : AddOnsNotice

    data object OtherKind : AddOnsNotice

    data object Damaged : AddOnsNotice

    data class NotEnoughRoom(
        val needed: Long,
        val free: Long,
    ) : AddOnsNotice

    data object Zip : AddOnsNotice

    data object Failed : AddOnsNotice

    data object RemoveFailed : AddOnsNotice

    /** The game process is running: nothing can be changed. */
    data object GameOpen : AddOnsNotice
}

/** Whether the notice reports a change made, not a refusal or a failure. */
val AddOnsNotice.isSuccess: Boolean
    get() = this is AddOnsNotice.Added || this is AddOnsNotice.Removed

/** The notice of an installation that ended with [result]; null for one the player cancelled. [replaced]: that kind was installed before. */
fun noticeOf(
    result: CiaInstall,
    replaced: Boolean,
): AddOnsNotice? =
    when (result) {
        is CiaInstall.Installed -> AddOnsNotice.Added(result.kind, replaced)
        CiaInstall.Encrypted -> AddOnsNotice.Encrypted
        CiaInstall.AnotherGame -> AddOnsNotice.AnotherGame
        CiaInstall.IsGame -> AddOnsNotice.IsGame
        CiaInstall.OtherKind -> AddOnsNotice.OtherKind
        CiaInstall.Damaged -> AddOnsNotice.Damaged
        is CiaInstall.NotEnoughRoom -> AddOnsNotice.NotEnoughRoom(result.needed, result.free)
        CiaInstall.Cancelled -> null
        is CiaInstall.Failed -> AddOnsNotice.Failed
    }

sealed interface AddOnsLoad {
    /** [titleId] is the game's, read in its file; [installed] the update and DLC put in place for it. */
    class Ready(
        val titleId: Long,
        val installed: List<InstalledContent>,
    ) : AddOnsLoad

    /** The game's file is of a kind that does not tell its title id (`.3dsx`, `.zcci`, `.zcxi`, a zip). */
    data object UnsupportedFile : AddOnsLoad

    /** The game's file or its folder cannot be read. */
    data object Unreachable : AddOnsLoad
}

/** The installation under way: [done] of [total] bytes of the file called [fileName], empty until its name is known. */
data class AddOnsProgress(
    val fileName: String,
    val done: Long,
    val total: Long,
) {
    val fraction: Float
        get() {
            if (total <= 0) {
                return 0f
            }
            return done.toFloat() / total
        }
}

/** What the app holds about the installation or removal for the game [gameKey]: one at a time, whatever the screen. */
data class AddOnsState(
    val gameKey: String? = null,
    val progress: AddOnsProgress? = null,
    val notice: AddOnsNotice? = null,
    val removing: Boolean = false,
) {
    val busy: Boolean
        get() = progress != null || removing

    fun progressFor(key: String): AddOnsProgress? {
        if (gameKey != key) {
            return null
        }
        return progress
    }

    fun noticeFor(key: String): AddOnsNotice? {
        if (gameKey != key) {
            return null
        }
        return notice
    }
}

/** Where the updates and DLC screen reads what is installed and starts changing it. */
interface AddOnsSource {
    val state: StateFlow<AddOnsState>

    suspend fun load(game: Game): AddOnsLoad

    /** Starts adding the `.cia` of [document] to [game]; ignored while a change runs. */
    fun install(
        game: Game,
        document: Uri,
    )

    /** Starts removing the [kind] installed for [game]; ignored while a change runs. */
    fun remove(
        game: Game,
        titleId: Long,
        kind: CiaKind,
    )

    fun cancel()

    fun dismissNotice()
}
