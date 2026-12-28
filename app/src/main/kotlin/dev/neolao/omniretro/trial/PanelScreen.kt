package dev.neolao.omniretro.trial

import android.content.Context
import android.net.Uri
import android.util.Log
import android.widget.FrameLayout
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.neolao.omniretro.R
import dev.neolao.omniretro.display.SlotDp
import dev.neolao.omniretro.folder.StoreReadTree
import dev.neolao.omniretro.settings.FolderRole
import dev.neolao.omniretro.settings.Settings
import dev.neolao.omniretro.settings.hasAccess
import dev.neolao.omniretro.settings.keepAccess
import dev.neolao.omniretro.settings.rememberFolderPicker
import dev.neolao.omniretro.settings.romFolderName
import dev.neolao.omniretro.touch.Rect
import dev.neolao.omniretro.ui.GroupNote
import dev.neolao.omniretro.ui.GroupSubtitle
import dev.neolao.omniretro.ui.ListRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private const val MIN_HEIGHT_DP = 110f

/** What the picture takes of the width in landscape. */
private const val PICTURE_SHARE = 0.66f

/** Reads the panels folder for the game [crc] of [system]; null when no folder is chosen or the console has no panels. Blocking. */
fun searchPanel(
    context: Context,
    system: String,
    crc: String,
): PanelSearch? {
    val console = PANEL_CONSOLES[system]
    val uri = Settings(context).panelsFolderUri
    if (console == null || uri == null || !hasAccess(context, uri, write = false)) {
        return null
    }
    try {
        return findPanel(StoreReadTree.root(context.contentResolver, Uri.parse(uri)), console.id, crc)
    } catch (e: IOException) {
        Log.w("OmniRetro", "Cannot read the panels folder", e)
        return null
    }
}

/** In landscape the panel stands on the right of the picture, down to the first control there. */
fun besidePicture(
    content: Rect,
    controls: List<Rect>,
): Pair<SlotDp, Rect> {
    val left = content.width * PICTURE_SHARE
    val firstControl = controls.filter { it.right > left }.minOfOrNull { it.top } ?: content.height
    val place = Rect(left, 0f, content.width, maxOf(firstControl, MIN_HEIGHT_DP))
    return SlotDp(0f, 0f, left, content.height) to place
}

/** In portrait the panel goes under the picture, down to the first control; at least [MIN_HEIGHT_DP], behind the controls then. */
fun underPicture(
    content: Rect,
    picture: Rect,
    controls: List<Rect>,
): Rect {
    val firstControl = controls.filter { it.top >= picture.bottom - 1 }.minOfOrNull { it.top } ?: content.height
    val bottom = maxOf(firstControl, picture.bottom + MIN_HEIGHT_DP)
    return Rect(0f, picture.bottom, content.width, minOf(bottom, content.height))
}

@Composable
fun PanelArea(
    panel: PanelView,
    place: Rect,
) {
    AndroidView(
        // A WebView alone draws its background over the whole window.
        factory = { context ->
            FrameLayout(context).apply {
                (panel.web.parent as? FrameLayout)?.removeView(panel.web)
                addView(
                    panel.web,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT,
                    ),
                )
            }
        },
        modifier =
            Modifier
                .offset(place.left.dp, place.top.dp)
                .size(place.width.dp, place.height.dp)
                .clipToBounds(),
        onRelease = { it.removeAllViews() },
    )
}

/** The panels folder in Settings. */
@Composable
fun PanelsFolderSection() {
    val context = LocalContext.current
    val settings = Settings(context)
    var folder by remember { mutableStateOf(settings.panelsFolderUri) }
    val scope = rememberCoroutineScope()
    val picker =
        rememberFolderPicker { uri ->
            if (uri != null) {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        if (keepAccess(context, uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)) {
                            settings.panelsFolderUri = uri.toString()
                        }
                    }
                    folder = settings.panelsFolderUri
                }
            }
        }
    GroupSubtitle(stringResource(R.string.settings_panels_folder))
    val chosen = folder
    var label = stringResource(R.string.settings_panels_folder_none)
    if (chosen != null) {
        label = remember(chosen) { romFolderName(context.contentResolver, chosen) }
    }
    ListRow(label = label, onClick = { picker.launch(FolderRole.Rom) })
    GroupNote(stringResource(R.string.settings_panels_folder_note))
}
