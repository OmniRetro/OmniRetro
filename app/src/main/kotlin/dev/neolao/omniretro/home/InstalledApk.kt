package dev.neolao.omniretro.home

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.util.Log
import dev.neolao.omniretro.update.ApkIdentity
import dev.neolao.omniretro.update.Version
import dev.neolao.omniretro.update.isUpdateOf
import java.io.File

private const val LOG_TAG = "Updates"

/** Whether the file [apk] is the version [announced] of this very app; reads the whole file. */
internal fun isUpdateOfThisApp(
    context: Context,
    apk: File,
    announced: Version,
): Boolean {
    val packages = context.packageManager
    val installed = identityOf(packages.getPackageInfo(context.packageName, SIGNATURES))
    val found = packages.getPackageArchiveInfo(apk.path, SIGNATURES)?.let { identityOf(it) }
    val isUpdate = isUpdateOf(installed, announced, found)
    if (!isUpdate) {
        Log.w(
            LOG_TAG,
            "Refused as version $announced: ${found?.packageName} ${found?.versionName}, ${found?.certificates?.size} certificates",
        )
    }
    return isUpdate
}

// The flag of Android 9 that replaces it gives no signature for an APK file on some versions.
@Suppress("DEPRECATION")
private const val SIGNATURES = PackageManager.GET_SIGNATURES

@Suppress("DEPRECATION")
private fun identityOf(info: PackageInfo): ApkIdentity {
    val certificates = info.signatures.orEmpty().map { it.toCharsString() }
    return ApkIdentity(info.packageName, info.versionName.orEmpty(), certificates.toSet())
}
