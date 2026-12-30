package dev.neolao.omniretro.game

import android.view.HapticFeedbackConstants
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.R
import dev.neolao.omniretro.touch.ActionChange
import dev.neolao.omniretro.touch.Insets
import dev.neolao.omniretro.touch.PadButton
import dev.neolao.omniretro.touch.Point
import dev.neolao.omniretro.touch.Rect
import dev.neolao.omniretro.touch.StickHolds
import dev.neolao.omniretro.touch.StylusEvent
import dev.neolao.omniretro.touch.StylusTracker
import dev.neolao.omniretro.touch.TouchAction
import dev.neolao.omniretro.touch.TouchControl
import dev.neolao.omniretro.touch.TouchPlacement
import dev.neolao.omniretro.touch.actionChange
import dev.neolao.omniretro.touch.comboFaces
import dev.neolao.omniretro.touch.comboText
import dev.neolao.omniretro.touch.controlPoints
import dev.neolao.omniretro.touch.isOnControl
import dev.neolao.omniretro.touch.nextActions
import dev.neolao.omniretro.touch.nextSticks
import dev.neolao.omniretro.touch.ownFaceOf
import dev.neolao.omniretro.touch.padChange
import dev.neolao.omniretro.touch.padEvents
import dev.neolao.omniretro.touch.pressedButtons
import dev.neolao.omniretro.touch.stickAxes
import dev.neolao.omniretro.touch.stickEvents
import dev.neolao.omniretro.ui.faceName

/**
 * The system gesture insets still to keep controls out of, in dp, measured inside the safe drawing area the game
 * content is padded with: what that padding already removes is not counted twice.
 */
@Composable
fun rememberGestureInsets(): Insets {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val gestures = WindowInsets.systemGestures
    val safe = WindowInsets.safeDrawing
    return with(density) {
        Insets(
            left =
                (gestures.getLeft(density, direction) - safe.getLeft(density, direction))
                    .coerceAtLeast(
                        0,
                    ).toDp()
                    .value,
            top = (gestures.getTop(density) - safe.getTop(density)).coerceAtLeast(0).toDp().value,
            right =
                (gestures.getRight(density, direction) - safe.getRight(density, direction))
                    .coerceAtLeast(
                        0,
                    ).toDp()
                    .value,
            bottom = (gestures.getBottom(density) - safe.getBottom(density)).coerceAtLeast(0).toDp().value,
        )
    }
}

/**
 * The gamepad drawn over the whole game content, sending what the fingers press to [sink]. Every pressed
 * button is released when the controls leave the screen or [placement] changes. Action buttons go to [onActions]
 * instead, never to [sink]; the ones held are released the same way. [opacity] fades the drawing only:
 * the controls answer touches as much as ever. A finger that goes down on the [lowerScreen] (in dp, null when there is
 * none) and no control is the stylus: it goes to [onStylus] only.
 */
@Composable
fun TouchControls(
    placement: TouchPlacement,
    padId: String,
    sink: PadSink,
    onActions: (ActionChange) -> Unit,
    vibrate: Boolean,
    opacity: Float,
    lowerScreen: Rect?,
    onStylus: (StylusEvent) -> Unit,
) {
    val view = LocalView.current
    val density = LocalDensity.current.density
    val vibrateNow by rememberUpdatedState(vibrate)
    val held = remember(placement, sink) { mutableStateOf(emptySet<PadButton>()) }
    val heldActions = remember(placement, sink) { mutableStateOf(emptySet<TouchAction>()) }
    val sticks = remember(placement, sink) { mutableStateOf<StickHolds>(emptyMap()) }
    val latestOnActions by rememberUpdatedState(onActions)
    val latestLowerScreen by rememberUpdatedState(lowerScreen)
    val latestOnStylus by rememberUpdatedState(onStylus)
    val stylus = remember(placement, sink) { StylusTracker() }

    fun setPressed(next: Set<PadButton>) {
        val previous = held.value
        for (event in padEvents(previous, next)) {
            sink(event)
        }
        if (padChange(previous, next).vibrate && vibrateNow) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
        held.value = next
    }

    fun setSticks(next: StickHolds) {
        for (event in stickEvents(stickAxes(placement, sticks.value), stickAxes(placement, next))) {
            sink(event)
        }
        sticks.value = next
    }

    fun setActions(next: Set<TouchAction>) {
        val change = actionChange(heldActions.value, next)
        heldActions.value = next
        if (change.pressed.isEmpty() && change.released.isEmpty()) {
            return
        }
        latestOnActions(change)
        if (change.pressed.isNotEmpty() && vibrateNow) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }

    val onControl = { point: Point -> isOnControl(placement, point) }
    DisposableEffect(held) {
        onDispose {
            setPressed(emptySet())
            setSticks(emptyMap())
            setActions(emptySet())
            stylus.cancel()?.let { latestOnStylus(it) }
        }
    }

    Box(
        Modifier.fillMaxSize().pointerInput(held) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val fingers = event.changes.map { it.toFinger(density, onControl) }
                    stylus.update(fingers, latestLowerScreen)?.let { latestOnStylus(it) }
                    val controlFingers = fingers.filter { it.id !in stylus.excluded }
                    setSticks(nextSticks(placement, controlFingers, sticks.value))
                    val buttonFingers = controlFingers.filter { it.id !in sticks.value }
                    setPressed(pressedButtons(placement, controlPoints(buttonFingers)))
                    setActions(nextActions(placement, buttonFingers, heldActions.value))
                }
            }
        },
    ) {
        ControlsCanvas(placement, padId, held, sticks, opacity)
        ControlDescriptions(placement, padId)
    }
}

@Composable
private fun ControlDescriptions(
    placement: TouchPlacement,
    padId: String,
) {
    for ((control, shape) in placement.controls) {
        Description(shape.bounds, descriptionText(control, padId))
    }
}

@StringRes
internal fun descriptionOf(control: TouchControl): Int =
    when (control) {
        TouchControl.Dpad -> R.string.touch_dpad
        TouchControl.Ypad -> R.string.touch_ypad
        TouchControl.Cpad -> R.string.touch_cpad
        TouchControl.LeftStick -> R.string.touch_left_stick
        TouchControl.RightStick -> R.string.touch_right_stick
        TouchControl.Xpad -> R.string.touch_xpad
        TouchControl.RoundL -> R.string.touch_l
        TouchControl.RoundR -> R.string.touch_r
        TouchControl.A -> R.string.touch_a
        TouchControl.B -> R.string.touch_b
        TouchControl.X, TouchControl.KidneyX -> R.string.touch_x
        TouchControl.Y, TouchControl.KidneyY -> R.string.touch_y
        TouchControl.L -> R.string.touch_l
        TouchControl.R -> R.string.touch_r
        TouchControl.L2 -> R.string.touch_l2
        TouchControl.R2 -> R.string.touch_r2
        TouchControl.Start -> R.string.touch_start
        TouchControl.Select -> R.string.touch_select
        is TouchControl.Combo -> R.string.touch_combo
        is TouchControl.Action -> descriptionOf(control.action)
    }

@StringRes
internal fun descriptionOf(action: TouchAction): Int =
    when (action) {
        TouchAction.QuickSave -> R.string.touch_quick_save
        TouchAction.QuickLoad -> R.string.touch_quick_load
        TouchAction.FastForward -> R.string.touch_fast_forward
        TouchAction.Rewind -> R.string.touch_rewind
        TouchAction.Screen -> R.string.touch_screen
        TouchAction.Menu -> R.string.touch_menu
    }

/** What the control is called for the player on the pad [padId]: a combination names its buttons, a control with a face of its own there that face, in words. */
@Composable
internal fun descriptionText(
    control: TouchControl,
    padId: String,
): String {
    val context = LocalContext.current
    if (control is TouchControl.Combo) {
        val faces = comboFaces(control.buttons, padId)
        val names = comboText(faces) ?: faces.joinToString(" + ") { faceName(context, it) }
        return stringResource(R.string.touch_combo, names)
    }
    val face = ownFaceOf(control, padId)
    if (face != null) {
        return stringResource(R.string.touch_button, faceName(context, face))
    }
    return stringResource(descriptionOf(control))
}

@Composable
private fun Description(
    bounds: Rect,
    text: String,
) {
    Box(
        Modifier
            .offset(bounds.left.dp, bounds.top.dp)
            .size(bounds.width.dp, bounds.height.dp)
            .semantics { contentDescription = text },
    )
}

@Composable
internal fun ControlsCanvas(
    placement: TouchPlacement,
    padId: String,
    held: State<Set<PadButton>>,
    sticks: State<StickHolds>,
    opacity: Float,
) {
    val texts =
        ControlTexts(
            quickSave = stringResource(R.string.touch_quick_save_label),
            quickLoad = stringResource(R.string.touch_quick_load_label),
            start = stringResource(R.string.touch_start).uppercase(),
            select = stringResource(R.string.touch_select).uppercase(),
        )
    val drawn =
        remember(placement, padId, texts) {
            placement.controls.map { (control, shape) -> drawnControl(control, shape, padId, texts) }
        }
    val paint = remember { labelPaint() }
    val path = remember { Path() }
    Canvas(Modifier.fillMaxSize().alpha(opacity)) {
        val pressed = held.value
        val pushes = stickAxes(placement, sticks.value)
        for (item in drawn) {
            drawControl(item, pressed, pushes, paint, path)
        }
    }
}
