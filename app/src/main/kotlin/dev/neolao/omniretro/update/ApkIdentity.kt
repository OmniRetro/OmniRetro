package dev.neolao.omniretro.update

/** Who an APK, or an installed app, says it is; [certificates] are those it is signed with, as hexadecimal text. */
data class ApkIdentity(
    val packageName: String,
    val versionName: String,
    val certificates: Set<String>,
)

/**
 * Whether [found], the APK just downloaded, is the version [announced] of the app [installed]. Android itself refuses another
 * signature for the same package, but would install a package of another name as a new app.
 */
fun isUpdateOf(
    installed: ApkIdentity,
    announced: Version,
    found: ApkIdentity?,
): Boolean {
    if (found == null || found.certificates.isEmpty()) {
        return false
    }
    return found.packageName == installed.packageName &&
        found.certificates == installed.certificates &&
        Version.parse(found.versionName) == announced
}
