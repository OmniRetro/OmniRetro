package dev.neolao.omniretro.home

import android.app.Application
import android.content.pm.ApplicationInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.neolao.omniretro.settings.Settings
import dev.neolao.omniretro.sync.UPDATED_FROM_RELEASES
import dev.neolao.omniretro.update.CheckOrigin
import dev.neolao.omniretro.update.Fetch
import dev.neolao.omniretro.update.LaunchAction
import dev.neolao.omniretro.update.Release
import dev.neolao.omniretro.update.UpdateEvent
import dev.neolao.omniretro.update.UpdateSource
import dev.neolao.omniretro.update.UpdateState
import dev.neolao.omniretro.update.Version
import dev.neolao.omniretro.update.decodeRelease
import dev.neolao.omniretro.update.download
import dev.neolao.omniretro.update.encode
import dev.neolao.omniretro.update.fetchLatest
import dev.neolao.omniretro.update.fetchLatestTrial
import dev.neolao.omniretro.update.launchAction
import dev.neolao.omniretro.update.on
import dev.neolao.omniretro.update.pendingUpdate
import dev.neolao.omniretro.update.updateSourceOf
import dev.neolao.omniretro.update.versionOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Runs the update flow for the library screen: the launch check, the Settings check and the download.
 * It outlives a rotation, so an open dialog or a running download is kept.
 */
class UpdateModel(
    application: Application,
) : AndroidViewModel(application) {
    var state by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    /** Where the downloaded APK waits for the installer, in the folder the FileProvider shares. */
    val apk = File(File(application.cacheDir, "shared"), "OmniRetro-update.apk")

    private val installed: Version? =
        versionOf(
            application.packageManager
                .getPackageInfo(application.packageName, 0)
                .versionName
                .orEmpty(),
        )

    private val source: UpdateSource? = sourceOf(application)

    /** False in a build neither the releases nor the trials hold: it never checks. */
    val available = source != null

    private var downloading: Job? = null

    init {
        viewModelScope.launch { atLaunch() }
    }

    /** Applies [event], then starts the work the new state calls for. */
    fun send(event: UpdateEvent) {
        val before = state
        val after = before.on(event)
        state = after
        if (after is UpdateState.Checking && after.origin == CheckOrigin.Manual && before !is UpdateState.Checking) {
            viewModelScope.launch { check() }
        }
        if (after is UpdateState.Downloading && before !is UpdateState.Downloading) {
            startDownload(after.release)
        }
    }

    fun cancelDownload() {
        downloading?.cancel()
        send(UpdateEvent.Cancelled)
    }

    private fun sourceOf(application: Application): UpdateSource? {
        if (!UPDATED_FROM_RELEASES) {
            return null
        }
        val debuggable = application.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        return updateSourceOf(installed, debuggable)
    }

    private suspend fun atLaunch() {
        val current = installed
        if (current == null) {
            return
        }
        val action = withContext(Dispatchers.IO) { launchActionNow(current) }
        if (action == LaunchAction.Nothing) {
            return
        }
        send(UpdateEvent.CheckStarted(CheckOrigin.Launch))
        if (action is LaunchAction.Show) {
            send(UpdateEvent.CheckFound(action.release, current))
            return
        }
        check()
        if (state != UpdateState.Idle) {
            return
        }
        // The day's check failed silently: the update already found is still offered.
        val remembered = withContext(Dispatchers.IO) { decodeRelease(Settings(getApplication()).rememberedUpdate) }
        val pending = pendingUpdate(remembered, current)
        if (pending != null) {
            send(UpdateEvent.CheckStarted(CheckOrigin.Launch))
            send(UpdateEvent.CheckFound(pending, current))
        }
    }

    private fun launchActionNow(current: Version): LaunchAction {
        val settings = Settings(getApplication())
        var lastCheckAt = settings.lastUpdateCheckAt
        if (source == UpdateSource.Trials) {
            // Several trials may come out the same day: every launch looks.
            lastCheckAt = null
        }
        return launchAction(
            settings.checkForUpdates,
            available,
            lastCheckAt,
            System.currentTimeMillis(),
            decodeRelease(settings.rememberedUpdate),
            current,
        )
    }

    private suspend fun check() {
        val current = installed
        if (current == null) {
            send(UpdateEvent.CheckFailed)
            return
        }
        when (val fetch = fetchNewest()) {
            is Fetch.Fetched -> {
                remember(fetch.release, current)
                send(UpdateEvent.CheckFound(fetch.release, current))
            }
            Fetch.Unreachable -> send(UpdateEvent.CheckFailed)
        }
    }

    private suspend fun fetchNewest(): Fetch<Release> {
        if (source == UpdateSource.Trials) {
            return fetchLatestTrial()
        }
        return fetchLatest()
    }

    /** Records the day's check and the update found, so "Later" offers it again without a request. */
    private suspend fun remember(
        release: Release?,
        current: Version,
    ) {
        var text: String? = null
        if (release != null && release.version > current) {
            text = encode(release)
        }
        withContext(Dispatchers.IO) {
            val settings = Settings(getApplication())
            settings.lastUpdateCheckAt = System.currentTimeMillis()
            settings.rememberedUpdate = text
        }
    }

    private fun startDownload(release: Release) {
        downloading =
            viewModelScope.launch {
                val done =
                    download(
                        release.apkUrl,
                        release.apkSize,
                        apk,
                    ) { received -> viewModelScope.launch { send(UpdateEvent.Progress(received)) } }
                val genuine = done && keepIfGenuine(release)
                if (genuine) {
                    send(UpdateEvent.Downloaded)
                } else {
                    send(UpdateEvent.DownloadFailed)
                }
            }
    }

    /** False, and the file deleted, when what was downloaded is not the [release] of this app. */
    private suspend fun keepIfGenuine(release: Release): Boolean =
        withContext(Dispatchers.IO) {
            val genuine = isUpdateOfThisApp(getApplication(), apk, release.version)
            if (!genuine) {
                apk.delete()
            }
            genuine
        }
}
