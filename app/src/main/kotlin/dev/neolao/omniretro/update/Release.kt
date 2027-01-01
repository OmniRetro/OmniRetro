package dev.neolao.omniretro.update

import dev.neolao.omniretro.untrusted.jsonObjectOf
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private val HEADING_MARKER = Regex("^#{1,3} ")

/** A final release with its APK: [notes] are plain text, [apkSize] is in bytes. */
data class Release(
    val version: Version,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
)

/** The release of a GitHub `releases/latest` body with the APK for [abi], or null when it is malformed, not final or has no such APK. */
fun parseLatestRelease(
    json: String,
    abi: DeviceAbi,
): Release? {
    val published = parsePublishedRelease(json)
    if (published == null) {
        return null
    }
    val name = apkName(published.tag, abi)
    val apk = published.assets.firstOrNull { it.name == name }
    if (apk == null) {
        return null
    }
    return Release(published.version, plainNotes(published.body), apk.url, apk.size)
}

/** The newest trial of a GitHub `releases` body with the APK for [abi], or null when there is none or the body is malformed. */
fun parseLatestTrial(
    json: String,
    abi: DeviceAbi,
): Release? {
    val releases = parseArray(json)
    if (releases == null) {
        return null
    }
    return (0 until releases.length())
        .mapNotNull { releases.optJSONObject(it) }
        .mapNotNull { trialOf(it, abi) }
        .maxByOrNull { it.version }
}

private fun trialOf(
    root: JSONObject,
    abi: DeviceAbi,
): Release? {
    val tag = root.opt("tag_name") as? String
    if (tag == null || root.opt("draft") == true || root.opt("prerelease") != true) {
        return null
    }
    val version = Version.parseTrial(tag)
    val apk = assetsOf(root)?.firstOrNull { it.name == apkName(tag, abi) }
    if (version == null || apk == null) {
        return null
    }
    return Release(version, plainNotes((root.opt("body") as? String).orEmpty()), apk.url, apk.size)
}

/** A file of a GitHub release; [size] is in bytes. */
class ReleaseAsset(
    val name: String,
    val url: String,
    val size: Long,
)

/** A final release of any GitHub repository; [body] is Markdown, [assets] are those that can be downloaded. */
class PublishedRelease(
    val tag: String,
    val version: Version,
    val body: String,
    val assets: List<ReleaseAsset>,
)

/** The release of a GitHub `releases/latest` body, or null when it is malformed, not final or not tagged with a version. */
fun parsePublishedRelease(json: String): PublishedRelease? {
    val root = parseObject(json)
    if (root == null) {
        return null
    }
    if (root.opt("draft") == true || root.opt("prerelease") == true) {
        return null
    }
    val tag = root.opt("tag_name") as? String
    if (tag == null) {
        return null
    }
    val version = Version.parse(tag)
    val assets = assetsOf(root)
    if (version == null || assets == null) {
        return null
    }
    return PublishedRelease(tag, version, (root.opt("body") as? String).orEmpty(), assets)
}

/** The files of a release that can be downloaded, null when it has no readable list of them. */
private fun assetsOf(release: JSONObject): List<ReleaseAsset>? {
    val assets = release.opt("assets") as? JSONArray
    if (assets == null) {
        return null
    }
    return (0 until assets.length()).mapNotNull { assets.optJSONObject(it)?.let(::assetOf) }
}

// The names .github/workflows/build-apk.yml publishes.
private fun apkName(
    tag: String,
    abi: DeviceAbi,
): String {
    if (abi == DeviceAbi.Only32Bit) {
        return "OmniRetro-$tag-32bit.apk"
    }
    return "OmniRetro-$tag.apk"
}

private fun assetOf(asset: JSONObject): ReleaseAsset? {
    val name = asset.opt("name") as? String
    val url = asset.opt("browser_download_url") as? String
    val size = (asset.opt("size") as? Number)?.toLong()
    if (name == null || url == null || !url.startsWith("https://") || size == null || size <= 0) {
        return null
    }
    return ReleaseAsset(name, url, size)
}

private fun plainNotes(markdown: String): String =
    markdown
        .lines()
        .joinToString("\n") { it.replace(HEADING_MARKER, "") }
        .trim()

/** The text of [release], to remember it in one value. */
fun encode(release: Release): String =
    JSONObject()
        .put("version", release.version.toString())
        .put("notes", release.notes)
        .put("apkUrl", release.apkUrl)
        .put("apkSize", release.apkSize)
        .toString()

/** The release [text] holds, or null when it is absent or not what [encode] wrote. */
fun decodeRelease(text: String?): Release? {
    if (text == null) {
        return null
    }
    val root = parseObject(text)
    if (root == null) {
        return null
    }
    val version = (root.opt("version") as? String)?.let(::versionOf)
    val notes = root.opt("notes") as? String
    val url = root.opt("apkUrl") as? String
    val size = (root.opt("apkSize") as? Number)?.toLong()
    if (version == null || notes == null) {
        return null
    }
    if (url == null || !url.startsWith("https://") || size == null || size <= 0) {
        return null
    }
    return Release(version, notes, url, size)
}

private fun parseArray(text: String): JSONArray? {
    try {
        // Inside an object: jsonObjectOf is the reader that survives a hostile text.
        return jsonObjectOf("{\"list\":$text}").optJSONArray("list")
    } catch (_: JSONException) {
        return null
    }
}

private fun parseObject(text: String): JSONObject? {
    try {
        return jsonObjectOf(text)
    } catch (_: JSONException) {
        return null
    }
}
