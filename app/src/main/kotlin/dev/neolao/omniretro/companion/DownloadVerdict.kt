package dev.neolao.omniretro.companion

import java.io.ByteArrayInputStream

/** Whether a downloaded companion can take the place of the one beside the game. */
enum class DownloadVerdict { Usable, NeedsNewerApp, Unusable }

/**
 * Checks the [downloaded] file announced as [release] like one the player puts by hand, and that it is that version. It must be for the game
 * [crc] of [console], unless the [current] one already was not: the player chose it by its file name.
 */
fun verdictOn(
    downloaded: ByteArray,
    release: CompanionRelease,
    current: CompanionManifest,
    console: CompanionConsole,
    crc: Long,
): DownloadVerdict {
    val reading = readCompanion(ByteArrayInputStream(downloaded), console)
    if (reading == CompanionReading.NewerFormat) {
        return DownloadVerdict.NeedsNewerApp
    }
    if (reading !is CompanionReading.Ready || reading.companion.manifest.version != release.version) {
        return DownloadVerdict.Unusable
    }
    if (reading.companion.manifest.suits(console.id, crc) || !current.suits(console.id, crc)) {
        return DownloadVerdict.Usable
    }
    return DownloadVerdict.Unusable
}
