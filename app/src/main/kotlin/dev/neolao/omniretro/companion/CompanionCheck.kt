package dev.neolao.omniretro.companion

import dev.neolao.omniretro.untrusted.jsonObjectOf
import dev.neolao.omniretro.update.Version
import org.json.JSONException
import org.json.JSONObject

/** The last answer about the companion of a game: [source] is `owner/name`, [at] in milliseconds, [installed] the version beside the game. */
data class CompanionCheck(
    val source: String,
    val at: Long,
    val installed: Version,
    /** Null when the repository holds no companion. */
    val latest: CompanionRelease?,
) {
    /** The version to install, null when the one beside the game is the newest. */
    val newer: CompanionRelease? get() = latest?.takeIf { it.version > installed }
}

fun encode(check: CompanionCheck): String {
    val json =
        JSONObject()
            .put("source", check.source)
            .put("at", check.at)
            .put("installed", check.installed.toString())
    val latest = check.latest
    if (latest != null) {
        json.put("version", latest.version.toString()).put("url", latest.url).put("size", latest.size)
    }
    return json.toString()
}

/** The check [text] holds, or null when it is absent or not what [encode] wrote. */
fun decodeCompanionCheck(text: String?): CompanionCheck? {
    if (text == null) {
        return null
    }
    try {
        val json = jsonObjectOf(text)
        val installed = Version.parse(json.getString("installed"))
        if (installed == null) {
            return null
        }
        return CompanionCheck(json.getString("source"), json.getLong("at"), installed, latestIn(json))
    } catch (_: JSONException) {
        return null
    }
}

private fun latestIn(json: JSONObject): CompanionRelease? {
    val version = Version.parse(json.optString("version"))
    if (version == null) {
        return null
    }
    return CompanionRelease(version, json.getString("url"), json.getLong("size"))
}
