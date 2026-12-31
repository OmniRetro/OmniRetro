package dev.neolao.omniretro.settings

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import dev.neolao.omniretro.R
import dev.neolao.omniretro.display.DisplaySettings
import dev.neolao.omniretro.display.defaultDisplayOf
import dev.neolao.omniretro.display.pictureLayout
import dev.neolao.omniretro.game.DiscardDialog
import dev.neolao.omniretro.game.TouchEditScreen
import dev.neolao.omniretro.game.TouchEditSetup
import dev.neolao.omniretro.game.TouchEditor
import dev.neolao.omniretro.game.rememberGestureInsets
import dev.neolao.omniretro.game.rewindOffered
import dev.neolao.omniretro.touch.ContentSize
import dev.neolao.omniretro.touch.GameShape
import dev.neolao.omniretro.touch.Rect
import dev.neolao.omniretro.touch.TouchPlacement
import dev.neolao.omniretro.touch.TouchProfile
import dev.neolao.omniretro.touch.availableActions
import dev.neolao.omniretro.touch.gameShapeOfPad
import dev.neolao.omniretro.touch.lowerScreenRect
import dev.neolao.omniretro.touch.playedLayout
import dev.neolao.omniretro.touch.showsOneScreen
import dev.neolao.omniretro.touch.splitScreen
import dev.neolao.omniretro.touch.touchArea
import dev.neolao.omniretro.touch.upperScreenRect
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.EdgeToEdgeBars
import dev.neolao.omniretro.ui.HiddenBarsActivity
import dev.neolao.omniretro.ui.OmniRetroTheme
import dev.neolao.omniretro.ui.inDp
import dev.neolao.omniretro.ui.pictureSlotOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val EXTRA_SYSTEM = "system"
private const val EXTRA_PAD_ID = "pad_id"
private const val EXTRA_LANDSCAPE = "landscape"
private const val EXTRA_PROFILE_ID = "profile_id"

/** How long the screen may stay in the wrong shape before the player is told Android keeps it so. */
private const val REFUSAL_DELAY_MS = 1000L

/**
 * The touch editor of the game screen, opened from a console's settings on one profile of one pad id and orientation:
 * the screen turns to that orientation, a grey rectangle stands for the game picture as the console's display settings
 * draw it, and Done writes the profile.
 */
class TouchEditorActivity : HiddenBarsActivity() {
    private val system by lazy { intent.getStringExtra(EXTRA_SYSTEM).orEmpty() }
    private val padId by lazy { intent.getStringExtra(EXTRA_PAD_ID).orEmpty() }
    private val landscape by lazy { intent.getBooleanExtra(EXTRA_LANDSCAPE, true) }
    private var display by mutableStateOf<DisplaySettings?>(null)

    private val profiles by lazy { touchProfiles(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val profile = profiles.list(padId, landscape).firstOrNull { it.id == intent.getIntExtra(EXTRA_PROFILE_ID, -1) }
        if (profile == null) {
            finish()
            return
        }
        var wanted = GameOrientation.PORTRAIT
        if (landscape) {
            wanted = GameOrientation.LANDSCAPE
        }
        requestedOrientation = wanted.requested
        hideSystemBars()
        lifecycleScope.launch { display = loadDisplay() }
        setContent {
            val look = rememberGameLook(appearanceOf(this))
            OmniRetroTheme(look) {
                EdgeToEdgeBars(look.dark)
                EditorScreen(profile)
            }
        }
    }

    /** The display settings of the console, the default ones when the config folder cannot be reached. */
    private suspend fun loadDisplay(): DisplaySettings {
        val result = activeConfigStore(applicationContext).systemDisplay(system)
        if (result is ConfigResult.Ready) {
            return result.value
        }
        return defaultDisplayOf(system)
    }

    @Composable
    private fun EditorScreen(profile: TouchProfile) {
        var edit by remember { mutableStateOf<ProfileEdit?>(null) }
        var confirming by remember { mutableStateOf(false) }

        fun goBack() {
            if (confirming) {
                confirming = false
            } else if (edit?.editor?.dirty == true) {
                confirming = true
            } else {
                finish()
            }
        }
        BackHandler { goBack() }
        val shownDisplay = display
        if (shownDisplay == null) {
            return
        }
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val content = ContentSize(maxWidth.value, maxHeight.value)
            if ((content.width > content.height) == landscape) {
                Editor(profile, content, shownDisplay, edit, onEdit = { edit = it }, onCancel = { goBack() })
            } else {
                WrongShape(landscape, onBack = { goBack() })
            }
            if (confirming) {
                DiscardDialog(onDiscard = { finish() }, onKeepEditing = { confirming = false }, onBack = { goBack() })
            }
        }
    }

    @Composable
    private fun Editor(
        profile: TouchProfile,
        content: ContentSize,
        display: DisplaySettings,
        edit: ProfileEdit?,
        onEdit: (ProfileEdit) -> Unit,
        onCancel: () -> Unit,
    ) {
        val gestureInsets = rememberGestureInsets()
        val density = LocalDensity.current.density
        val shape = remember(display) { gameShapeOfPad(system, padId, display, landscape) }
        // The controls and the picture follow the measures while they settle, and stay together as they are once the player changed something.
        LaunchedEffect(content, gestureInsets, density, shape) {
            if (edit?.editor?.dirty != true) {
                val placement = splitScreen(content, gestureInsets, shape.touchLayout(display.aspect), padId)
                val slot = pictureSlotOf(touchShown = true, placement, content, display)
                val picture = pictureLayout(slot, density, landscape, shape.size, display).rect.inDp(density)
                val setup = touchEditSetup(profile, placement, touchArea(content, gestureInsets))
                onEdit(ProfileEdit(setup, picture, setup.newEditor()))
            }
        }
        if (edit == null) {
            return
        }
        val setup = edit.setup
        val editor = edit.editor
        GamePicture(shape, edit.picture)
        TouchEditScreen(
            editor,
            padId,
            setup.actions,
            setup.vibrate,
            onChange = { onEdit(edit.copy(editor = it)) },
            onCancel = onCancel,
            onDone = {
                setup.onSave(setup.profileId, landscape, editor.layoutChange, editor.opacity)
                finish()
            },
        )
    }

    private fun touchEditSetup(
        profile: TouchProfile,
        defaultPlacement: TouchPlacement,
        area: Rect,
    ): TouchEditSetup {
        val settings = Settings(this)
        val actions =
            availableActions(
                statesSupported = true,
                rewindEnabled = rewindOffered(system, settings.rewindEnabled),
                oneScreen = showsOneScreen(system, padId),
            )
        return TouchEditSetup(
            defaultPlacement,
            playedLayout(defaultPlacement, profile.layout, area),
            profile.id,
            area,
            profile.opacityOr(settings.touchOpacity),
            actions,
            settings.vibrateOnTouch,
            padId,
        ) { id, isLandscape, change, opacity -> profiles.saveEdit(padId, isLandscape, id, change, opacity) }
    }

    companion object {
        fun intent(
            context: Context,
            system: String,
            padId: String,
            landscape: Boolean,
            profileId: Int,
        ): Intent =
            Intent(context, TouchEditorActivity::class.java)
                .putExtra(EXTRA_SYSTEM, system)
                .putExtra(EXTRA_PAD_ID, padId)
                .putExtra(EXTRA_LANDSCAPE, landscape)
                .putExtra(EXTRA_PROFILE_ID, profileId)
    }
}

/** The edit in progress: the [editor], what it was opened with, and the [picture] (dp) measured at the same moment. */
private data class ProfileEdit(
    val setup: TouchEditSetup,
    val picture: Rect,
    val editor: TouchEditor,
)

/** Grey rectangles standing for what the game draws in [picture] (dp): the game picture, and the touch screen of a two-screen console. */
@Composable
private fun GamePicture(
    shape: GameShape,
    picture: Rect,
) {
    var lower: Rect? = null
    val twoScreens = shape.twoScreens
    if (twoScreens != null) {
        lower = lowerScreenRect(picture, twoScreens.core, twoScreens.view)
    }
    val upper = upperScreenRect(picture, lower)
    if (upper != null) {
        ScreenBox(upper, stringResource(R.string.touch_edit_game_picture))
    }
    if (lower != null) {
        ScreenBox(lower, stringResource(R.string.touch_edit_touch_screen))
    }
}

@Composable
private fun ScreenBox(
    rect: Rect,
    label: String,
) {
    Box(
        Modifier
            .offset(rect.left.dp, rect.top.dp)
            .size(rect.width.dp, rect.height.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Shown while the screen has the other orientation: nothing during the turn, then a message when Android refuses it (split screen). */
@Composable
private fun WrongShape(
    wantsLandscape: Boolean,
    onBack: () -> Unit,
) {
    var refused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(REFUSAL_DELAY_MS)
        refused = true
    }
    if (!refused) {
        return
    }
    var message = R.string.touch_edit_needs_portrait
    if (wantsLandscape) {
        message = R.string.touch_edit_needs_landscape
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(message), textAlign = TextAlign.Center)
        AppButton(
            ButtonKind.Primary,
            onBack,
            Modifier.padding(top = 16.dp),
        ) { Text(stringResource(R.string.game_back)) }
    }
}
