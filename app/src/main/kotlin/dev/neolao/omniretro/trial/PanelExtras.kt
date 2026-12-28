package dev.neolao.omniretro.trial

import android.content.Intent

private const val EXTRA_NAME = "panel_name"
private const val EXTRA_URI = "panel_uri"
private const val EXTRA_OTHER_VERSION = "panel_other_version"
private const val EXTRA_BROKEN = "panel_broken"

/** What the library found beside a game, for the game screen. */
class PanelExtras(
    val fileName: String?,
    val uri: String?,
    val otherVersion: Boolean,
    val broken: List<String>,
)

fun Intent.withPanel(panel: PanelExtras?): Intent {
    if (panel == null) {
        return this
    }
    return putExtra(EXTRA_NAME, panel.fileName)
        .putExtra(EXTRA_URI, panel.uri)
        .putExtra(EXTRA_OTHER_VERSION, panel.otherVersion)
        .putExtra(EXTRA_BROKEN, panel.broken.toTypedArray())
}

fun Intent.panel(): PanelExtras =
    PanelExtras(
        getStringExtra(EXTRA_NAME),
        getStringExtra(EXTRA_URI),
        getBooleanExtra(EXTRA_OTHER_VERSION, false),
        getStringArrayExtra(EXTRA_BROKEN).orEmpty().toList(),
    )
