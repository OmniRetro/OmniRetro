package dev.neolao.omniretro.companion

import dev.neolao.omniretro.update.Fetch
import dev.neolao.omniretro.update.Version
import dev.neolao.omniretro.update.fetchLatestOf
import dev.neolao.omniretro.update.parsePublishedRelease

private val GITHUB_REPOSITORY =
    Regex("https://(?:www\\.)?github\\.com/([A-Za-z0-9-]+)/([A-Za-z0-9._-]+?)/?", RegexOption.IGNORE_CASE)

/** A version of a companion that can be downloaded; [size] is in bytes. */
data class CompanionRelease(
    val version: Version,
    val url: String,
    val size: Long,
)

data class GitHubRepository(
    val owner: String,
    val name: String,
) {
    val path: String get() = "$owner/$name"

    /** The page where a player finds the file by hand. */
    val releasePage: String get() = "https://github.com/$path/releases/latest"
}

/**
 * The repository of an `updates` address, null for an address OmniRetro does not follow. The address is free: another
 * place to look for versions gets its own type here.
 */
fun repositoryAt(address: String): GitHubRepository? {
    val match = GITHUB_REPOSITORY.matchEntire(address.trim())
    if (match == null) {
        return null
    }
    val (owner, name) = match.destructured
    if (name.all { it == '.' }) {
        return null
    }
    return GitHubRepository(owner, name)
}

/** The companion of a GitHub `releases/latest` body, null when it holds none that could be opened. */
fun parseCompanionRelease(json: String): CompanionRelease? {
    val published = parsePublishedRelease(json)
    if (published == null) {
        return null
    }
    val file = published.assets.firstOrNull { it.name.endsWith(COMPANION_EXTENSION, ignoreCase = true) }
    if (file == null || file.size > MAX_TOTAL_BYTES) {
        return null
    }
    return CompanionRelease(published.version, file.url, file.size)
}

suspend fun fetchCompanionRelease(repository: GitHubRepository): Fetch<CompanionRelease> =
    fetchLatestOf(repository.path, ::parseCompanionRelease)
