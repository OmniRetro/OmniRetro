package dev.neolao.omniretro.companion

import dev.neolao.omniretro.update.Fetch
import dev.neolao.omniretro.update.Version
import dev.neolao.omniretro.update.checksAtLaunch
import java.io.IOException

/** A companion beside a game that says which version it is and gives an address OmniRetro follows. */
data class FollowedCompanion(
    val version: Version,
    val repository: GitHubRepository,
)

/** Null when the companion does not say its version, gives no address or one that OmniRetro does not follow. */
fun followedCompanionOf(manifest: CompanionManifest): FollowedCompanion? {
    val version = manifest.version
    val repository = repositoryAt(manifest.updates)
    if (version == null || repository == null) {
        return null
    }
    return FollowedCompanion(version, repository)
}

interface CompanionCheckStore {
    fun companionCheck(gameKey: String): CompanionCheck?

    @Throws(IOException::class)
    fun setCompanionCheck(
        gameKey: String,
        check: CompanionCheck,
    )
}

/** What a search asked by the player gave. */
sealed interface CompanionAnswer {
    data class Newer(
        val release: CompanionRelease,
    ) : CompanionAnswer

    data object UpToDate : CompanionAnswer

    data object Unreachable : CompanionAnswer
}

/** Looks for newer versions of companions, for the library and for the running game. Blocking on the store: call off the main thread. */
class CompanionSearch(
    private val store: CompanionCheckStore,
    private val isAutomatic: () -> Boolean,
    private val fetch: suspend (GitHubRepository) -> Fetch<CompanionRelease>,
    private val now: () -> Long,
) {
    /** The newer version known for [companion]; its repository is asked first when searches are automatic and the last answer is a day old. */
    suspend fun look(
        gameKey: String,
        companion: FollowedCompanion,
    ): CompanionRelease? {
        val known = knownCheck(gameKey, companion)
        if (!checksAtLaunch(isAutomatic(), available = true, known?.at, now())) {
            return known?.newer
        }
        return when (val answer = ask(gameKey, companion)) {
            is CompanionAnswer.Newer -> answer.release
            CompanionAnswer.UpToDate -> null
            CompanionAnswer.Unreachable -> known?.newer
        }
    }

    /** The newer version already found for [companion], without asking anything. */
    fun known(
        gameKey: String,
        companion: FollowedCompanion,
    ): CompanionRelease? = knownCheck(gameKey, companion)?.newer

    /** Remembers that [companion] is now the one beside the game. */
    fun noteInstalled(
        gameKey: String,
        companion: FollowedCompanion,
    ) {
        knownCheck(gameKey, companion)
    }

    /** Asks the repository of [companion] now. */
    suspend fun ask(
        gameKey: String,
        companion: FollowedCompanion,
    ): CompanionAnswer {
        val fetched = fetch(companion.repository)
        if (fetched !is Fetch.Fetched) {
            return CompanionAnswer.Unreachable
        }
        val check = CompanionCheck(companion.repository.path, now(), companion.version, fetched.release)
        keep(gameKey, check)
        val newer = check.newer
        if (newer == null) {
            return CompanionAnswer.UpToDate
        }
        return CompanionAnswer.Newer(newer)
    }

    /** The kept check, brought to the version beside the game: the player may have replaced the file by hand. Null when it is about another repository. */
    private fun knownCheck(
        gameKey: String,
        companion: FollowedCompanion,
    ): CompanionCheck? {
        val kept = store.companionCheck(gameKey)
        if (kept == null || kept.source != companion.repository.path) {
            return null
        }
        if (kept.installed == companion.version) {
            return kept
        }
        val current = kept.copy(installed = companion.version)
        keep(gameKey, current)
        return current
    }

    /** A check that cannot be kept only costs another request. */
    private fun keep(
        gameKey: String,
        check: CompanionCheck,
    ) {
        try {
            store.setCompanionCheck(gameKey, check)
        } catch (_: IOException) {
            return
        }
    }
}
