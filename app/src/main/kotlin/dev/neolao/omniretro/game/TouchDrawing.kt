package dev.neolao.omniretro.game

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import dev.neolao.omniretro.touch.ButtonFace
import dev.neolao.omniretro.touch.ButtonPaint
import dev.neolao.omniretro.touch.C_BUTTON_DISTANCE
import dev.neolao.omniretro.touch.C_BUTTON_RADIUS
import dev.neolao.omniretro.touch.Circle
import dev.neolao.omniretro.touch.ComboCell
import dev.neolao.omniretro.touch.ControlLook
import dev.neolao.omniretro.touch.CrossForm
import dev.neolao.omniretro.touch.KIDNEY_HALF_ANGLE
import dev.neolao.omniretro.touch.Kidney
import dev.neolao.omniretro.touch.PadButton
import dev.neolao.omniretro.touch.Point
import dev.neolao.omniretro.touch.Rect
import dev.neolao.omniretro.touch.Shape
import dev.neolao.omniretro.touch.StickAxes
import dev.neolao.omniretro.touch.StickSide
import dev.neolao.omniretro.touch.TouchControl
import dev.neolao.omniretro.touch.actionLabel
import dev.neolao.omniretro.touch.buttonFace
import dev.neolao.omniretro.touch.comboCells
import dev.neolao.omniretro.touch.comboFaces
import dev.neolao.omniretro.touch.comboText
import dev.neolao.omniretro.touch.controlLook
import dev.neolao.omniretro.touch.crossButtons
import dev.neolao.omniretro.touch.isPressedIn
import dev.neolao.omniretro.touch.ownFaceOf
import dev.neolao.omniretro.touch.triangleHeight
import dev.neolao.omniretro.ui.drawSymbol
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.geometry.Rect as ComposeRect

private val RIM = Color(0xFFB9BEDD)
private val STICK_BASE = Color(0xFF1B1D23)
private const val RIM_WIDTH_DP = 2f
private const val PRESSED_SCALE = 0.94f
private const val DPAD_ARM_WIDTH = 48f
private const val DPAD_ARM_LENGTH = 72f
private const val LABEL_SIZE_SP = 14f
private const val ARM_LABEL_FRACTION = 0.6f
private const val KNOB_FRACTION = 0.45f
private const val MEMBER_TEXT_FRACTION = 0.55f
private const val SQUARE_HALF_SIDE = 0.8f
private const val SQUARE_CORNER = 0.25f
private const val DISC_INSET = 0.1f
private const val SPLIT_HALF_WIDTH = 0.33f
private const val SPLIT_SHOULDER = 0.42f
private const val SPLIT_TIP = 0.145f
private const val TRIANGLE_LABEL_DROP = 0.27f
private const val TRIANGLE_LABEL_SIZE_SP = 11f

/** What a control shows on its button; a combination with a symbol draws its members in [cells], one each. */
internal sealed interface ControlFace {
    class Single(
        val face: ButtonFace,
    ) : ControlFace

    class Members(
        val faces: List<ButtonFace>,
        val cells: List<ComboCell>,
    ) : ControlFace
}

/** A [ButtonPaint] as the colors the canvas takes. */
internal class DrawnPaint(
    paint: ButtonPaint,
) {
    val fill = Color(paint.fill)
    val pressedFill = Color(paint.pressedFill)
    val ink = Color(paint.ink)
}

/** The disc under a cross, with the [cross] drawn on it, a little smaller than the disc. */
internal class DrawnDisc(
    val fill: Color,
    val cross: Circle,
)

/** The outline of a [Kidney] around its [center], and the middle of its band, all in dp. */
internal class DrawnBand(
    val path: Path,
    val center: Point,
    val middle: Point,
)

/** A control with everything it draws that does not change from one frame to the next. */
internal class DrawnControl(
    val control: TouchControl,
    val shape: Shape,
    val face: ControlFace,
    val armFaces: Map<PadButton, ButtonFace>,
    val look: ControlLook,
    val colors: DrawnPaint,
    val disc: DrawnDisc?,
    val band: DrawnBand?,
)

/** The words the buttons that are not a game button show. */
internal data class ControlTexts(
    val quickSave: String,
    val quickLoad: String,
    val start: String,
    val select: String,
)

internal fun drawnControl(
    control: TouchControl,
    shape: Shape,
    padId: String,
    texts: ControlTexts,
): DrawnControl {
    val arms = control.crossButtons().orEmpty().mapValues { (_, button) -> buttonFace(padId, button) }
    val face = faceOf(control, padId, texts)
    var look = controlLook(padId, control)
    if (face is ControlFace.Members) {
        // The colors of the symbols are only readable on their dark fill.
        look = look.copy(paint = ButtonPaint.Symbol)
    }
    var band: DrawnBand? = null
    if (shape is Kidney) {
        val center = shape.center
        band = DrawnBand(kidneyPath(shape, center, 1f), center, shape.bandMiddle)
    }
    var disc: DrawnDisc? = null
    val discPaint = look.disc
    if (discPaint != null && shape is Circle) {
        disc = DrawnDisc(Color(discPaint.fill), Circle(shape.center, shape.radius * (1 - DISC_INSET)))
    }
    return DrawnControl(control, shape, face, arms, look, DrawnPaint(look.paint), disc, band)
}

private fun faceOf(
    control: TouchControl,
    padId: String,
    texts: ControlTexts,
): ControlFace {
    if (control is TouchControl.Combo) {
        val faces = comboFaces(control.buttons, padId)
        val text = comboText(faces)
        if (text == null) {
            return ControlFace.Members(faces, comboCells(faces.size))
        }
        return ControlFace.Single(ButtonFace.Text(text))
    }
    if (control is TouchControl.Action) {
        return ControlFace.Single(ButtonFace.Text(actionLabel(control.action, texts.quickSave, texts.quickLoad)))
    }
    val own = ownFaceOf(control, padId)
    if (own != null) {
        return ControlFace.Single(own)
    }
    if (control == TouchControl.Start) {
        return ControlFace.Single(ButtonFace.Text(texts.start))
    }
    if (control == TouchControl.Select) {
        return ControlFace.Single(ButtonFace.Text(texts.select))
    }
    return ControlFace.Single(ButtonFace.Text(control.name))
}

internal fun labelPaint(): Paint =
    Paint().apply {
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
        isFakeBoldText = true
    }

private fun DrawScope.px(dp: Float): Float = dp * density

/** The point at [x] and [y] dp, in pixels. */
private fun DrawScope.offsetOf(
    x: Float,
    y: Float,
): Offset = Offset(px(x), px(y))

/** [text] centred on [center], in the color and the size [paint] has. */
private fun DrawScope.drawLabel(
    text: String,
    center: Offset,
    paint: Paint,
) {
    drawContext.canvas.nativeCanvas.drawText(text, center.x, center.y + paint.textSize / 3, paint)
}

/** [face] centred on [center] px, a symbol at [radius] dp. */
private fun DrawScope.drawFace(
    face: ButtonFace,
    center: Offset,
    radius: Float,
    paint: Paint,
    path: Path,
) {
    when (face) {
        is ButtonFace.Text -> drawLabel(face.text, center, paint)
        is ButtonFace.Symbol ->
            drawSymbol(face.symbol, center, px(radius), Color(face.symbol.gameColor), path)
    }
}

/** [face] centred on [center] px, its symbols and cells sized from [radius] dp. */
private fun DrawScope.drawControlFace(
    face: ControlFace,
    center: Offset,
    radius: Float,
    paint: Paint,
    path: Path,
) {
    when (face) {
        is ControlFace.Single -> drawFace(face.face, center, radius, paint, path)
        is ControlFace.Members -> drawMembers(face, center, px(radius), paint, path)
    }
}

/** The members of a combination, one in each of its [cells] around [center], whose radius is [radius] px. */
private fun DrawScope.drawMembers(
    members: ControlFace.Members,
    center: Offset,
    radius: Float,
    paint: Paint,
    path: Path,
) {
    for (index in members.cells.indices) {
        val cell = members.cells[index]
        val cellCenter = Offset(center.x + cell.x * radius, center.y + cell.y * radius)
        when (val face = members.faces[index]) {
            is ButtonFace.Text -> drawFittedText(face.text, cellCenter, cell.size * radius, paint)
            is ButtonFace.Symbol ->
                drawSymbol(face.symbol, cellCenter, cell.symbolRadius * radius, Color(face.symbol.gameColor), path)
        }
    }
}

/** [text] centred on [center] and as large as fits a square of [side] px. */
private fun DrawScope.drawFittedText(
    text: String,
    center: Offset,
    side: Float,
    paint: Paint,
) {
    paint.textSize = side * MEMBER_TEXT_FRACTION
    val width = paint.measureText(text)
    if (width > side) {
        paint.textSize = paint.textSize * side / width
    }
    drawLabel(text, center, paint)
}

internal fun DrawScope.drawControl(
    item: DrawnControl,
    pressed: Set<PadButton>,
    pushes: Map<StickSide, StickAxes>,
    paint: Paint,
    path: Path,
) {
    paint.color = item.colors.ink.toArgb()
    paint.textSize = labelSize(item.look) * density
    val isPressed = item.control.isPressedIn(pressed)
    when (val shape = item.shape) {
        is Rect -> drawPill(item, shape, isPressed, paint, path)
        is Kidney -> drawKidney(item, shape, isPressed, paint, path)
        is Circle -> drawCircleControl(item, shape, pressed, pushes, paint, path)
    }
}

private fun DrawScope.drawCircleControl(
    item: DrawnControl,
    circle: Circle,
    pressed: Set<PadButton>,
    pushes: Map<StickSide, StickAxes>,
    paint: Paint,
    path: Path,
) {
    val control = item.control
    val side = StickSide.entries.firstOrNull { it.control == control }
    if (side != null) {
        drawStick(item, circle, pushes[side], paint)
        return
    }
    if (control == TouchControl.Dpad) {
        drawCross(item, circle, pressed, paint, path)
        return
    }
    val arms = control.crossButtons()
    if (arms != null) {
        drawCross(item, circle, arms.filterValues { it in pressed }.keys, paint, path)
        return
    }
    drawRound(item, circle, control.isPressedIn(pressed), paint, path)
}

private fun DrawScope.drawRound(
    item: DrawnControl,
    circle: Circle,
    pressed: Boolean,
    paint: Paint,
    path: Path,
) {
    val factor = pressedFactor(pressed)
    val center = Offset(px(circle.center.x), px(circle.center.y))
    val radius = px(circle.radius) * factor
    val fill = fillOf(item.colors, pressed)
    if (item.look.isSquare) {
        val half = radius * SQUARE_HALF_SIDE
        val topLeft = Offset(center.x - half, center.y - half)
        val corner = CornerRadius(radius * SQUARE_CORNER)
        drawRoundRect(fill, topLeft, Size(half * 2, half * 2), corner)
        drawRoundRect(rim(pressed), topLeft, Size(half * 2, half * 2), corner, Stroke(px(RIM_WIDTH_DP)))
    } else {
        drawCircle(fill, radius, center)
        drawCircle(rim(pressed), radius, center, style = Stroke(px(RIM_WIDTH_DP)))
    }
    drawControlFace(item.face, center, circle.radius * factor, paint, path)
}

/** A dark base with a knob at its centre, or, while a finger holds the stick, pushed by [axes] to at most the base's edge. */
private fun DrawScope.drawStick(
    item: DrawnControl,
    base: Circle,
    axes: StickAxes?,
    paint: Paint,
) {
    val center = Offset(px(base.center.x), px(base.center.y))
    val radius = px(base.radius)
    drawCircle(STICK_BASE, radius, center)
    drawCircle(RIM, radius, center, style = Stroke(px(RIM_WIDTH_DP)))
    val knobRadius = radius * KNOB_FRACTION
    var knob = center
    if (axes != null) {
        knob = Offset(center.x + axes.x * (radius - knobRadius), center.y + axes.y * (radius - knobRadius))
    }
    drawCircle(fillOf(item.colors, axes != null), knobRadius, knob)
    drawCircle(rim(axes != null), knobRadius, knob, style = Stroke(px(RIM_WIDTH_DP)))
    val label = item.look.label
    if (label != null) {
        drawLabel(label, knob, paint)
    }
}

private fun DrawScope.drawPill(
    item: DrawnControl,
    rect: Rect,
    pressed: Boolean,
    paint: Paint,
    path: Path,
) {
    val factor = pressedFactor(pressed)
    if (item.look.isTriangle) {
        drawTriangleButton(item, rect, factor, pressed, paint, path)
        return
    }
    val width = px(rect.width) * factor
    val height = px(rect.height) * factor
    val fill = fillOf(item.colors, pressed)
    val topLeft = Offset(px(rect.center.x) - width / 2, px(rect.center.y) - height / 2)
    drawRoundRect(fill, topLeft, Size(width, height), CornerRadius(height / 2))
    drawRoundRect(rim(pressed), topLeft, Size(width, height), CornerRadius(height / 2), Stroke(px(RIM_WIDTH_DP)))
    drawControlFace(item.face, Offset(topLeft.x + width / 2, topLeft.y + height / 2), rect.height / 2, paint, path)
}

/** A pill drawn as a triangle pointing up, taller than the pill but inside the same touch area. */
private fun DrawScope.drawTriangleButton(
    item: DrawnControl,
    rect: Rect,
    factor: Float,
    pressed: Boolean,
    paint: Paint,
    path: Path,
) {
    val halfWidth = px(rect.width) * factor / 2
    val tall = triangleHeight(rect.height)
    val halfHeight = px(tall) * factor / 2
    val center = Offset(px(rect.center.x), px(rect.center.y))
    path.reset()
    path.moveTo(center.x, center.y - halfHeight)
    path.lineTo(center.x + halfWidth, center.y + halfHeight)
    path.lineTo(center.x - halfWidth, center.y + halfHeight)
    path.close()
    drawPath(path, fillOf(item.colors, pressed))
    drawPath(path, rim(pressed), style = Stroke(px(RIM_WIDTH_DP), join = StrokeJoin.Round))
    val label = Offset(center.x, center.y + px(tall) * TRIANGLE_LABEL_DROP * factor)
    drawControlFace(item.face, label, rect.height / 2, paint, path)
}

/** A GameCube X or Y: the band of [kidney] drawn from its path, shrunk around its centre while pressed. */
private fun DrawScope.drawKidney(
    item: DrawnControl,
    kidney: Kidney,
    pressed: Boolean,
    paint: Paint,
    path: Path,
) {
    val band = checkNotNull(item.band)
    val factor = pressedFactor(pressed)
    val center = band.center
    val canvas = drawContext.canvas
    canvas.save()
    canvas.translate(px(center.x), px(center.y))
    canvas.scale(density * factor, density * factor)
    drawPath(band.path, fillOf(item.colors, pressed))
    drawPath(band.path, rim(pressed), style = Stroke(RIM_WIDTH_DP / factor))
    canvas.restore()
    val middle = band.middle
    val label = offsetOf(center.x + (middle.x - center.x) * factor, center.y + (middle.y - center.y) * factor)
    drawControlFace(item.face, label, kidney.halfThickness * factor, paint, path)
}

/** The outline of [kidney] with its points taken from [around] and multiplied by [scale]. */
internal fun kidneyPath(
    kidney: Kidney,
    around: Point,
    scale: Float,
): Path {
    val originX = (kidney.origin.x - around.x) * scale
    val originY = (kidney.origin.y - around.y) * scale
    val towards = Math.toDegrees(atan2(kidney.bulge.dy.toDouble(), kidney.bulge.dx.toDouble())).toFloat()
    val half = KIDNEY_HALF_ANGLE.toFloat()
    val first = towards - half
    val last = towards + half
    val outer = (kidney.radius + kidney.halfThickness) * scale
    val inner = (kidney.radius - kidney.halfThickness) * scale
    val end = kidney.halfThickness * scale
    val origin = Offset(originX, originY)
    val path = Path()
    path.moveTo(pointOn(origin, first, outer))
    path.arcTo(ComposeRect(origin, outer), first, 2 * half, forceMoveTo = false)
    path.arcTo(ComposeRect(pointOn(origin, last, kidney.radius * scale), end), last, 180f, forceMoveTo = false)
    path.arcTo(ComposeRect(origin, inner), last, -2 * half, forceMoveTo = false)
    path.arcTo(ComposeRect(pointOn(origin, first, kidney.radius * scale), end), first + 180f, 180f, forceMoveTo = false)
    path.close()
    return path
}

private fun pointOn(
    origin: Offset,
    degrees: Float,
    distance: Float,
): Offset {
    val radians = Math.toRadians(degrees.toDouble())
    return Offset(origin.x + distance * cos(radians).toFloat(), origin.y + distance * sin(radians).toFloat())
}

private fun Path.moveTo(point: Offset) = moveTo(point.x, point.y)

private fun Path.lineTo(point: Offset) = lineTo(point.x, point.y)

private val ARMS =
    listOf(
        PadButton.Up to (0f to -1f),
        PadButton.Down to (0f to 1f),
        PadButton.Left to (-1f to 0f),
        PadButton.Right to (1f to 0f),
    )

/**
 * The four arms of a cross (the D-pad, or a second cross with its arms' directions) in the form of its look, on its
 * disc if it has one; each arm shows an outward triangle or, when [item] has a face for its direction, that face; only
 * the arms in [directions] are highlighted.
 */
private fun DrawScope.drawCross(
    item: DrawnControl,
    circle: Circle,
    directions: Set<PadButton>,
    paint: Paint,
    path: Path,
) {
    var body = circle
    val disc = item.disc
    if (disc != null) {
        val center = Offset(px(circle.center.x), px(circle.center.y))
        drawCircle(disc.fill, px(circle.radius), center)
        drawCircle(RIM, px(circle.radius), center, style = Stroke(px(RIM_WIDTH_DP)))
        body = disc.cross
    }
    when (item.look.cross) {
        CrossForm.Plus -> drawPlus(item, body, directions, paint, path)
        CrossForm.Split -> drawSplit(item, body, directions, paint, path)
        CrossForm.Round -> drawRoundCross(item, body, directions, paint, path)
    }
}

private fun DrawScope.drawPlus(
    item: DrawnControl,
    dpad: Circle,
    pressed: Set<PadButton>,
    paint: Paint,
    path: Path,
) {
    val scale = dpad.radius / DPAD_ARM_LENGTH
    val width = DPAD_ARM_WIDTH * scale
    // Rims first, slightly larger, so the arms read as one cross with a single outline.
    for ((button, direction) in ARMS) {
        drawArm(dpad, direction, width, rim(button in pressed), grow = RIM_WIDTH_DP)
    }
    for ((button, direction) in ARMS) {
        drawArm(dpad, direction, width, fillOf(item.colors, button in pressed), grow = 0f)
        drawArmGlyph(item, item.armFaces[button], dpad, direction, scale, paint, path)
    }
}

private fun DrawScope.drawArmGlyph(
    item: DrawnControl,
    face: ButtonFace?,
    dpad: Circle,
    direction: Pair<Float, Float>,
    scale: Float,
    paint: Paint,
    path: Path,
) {
    if (face == null) {
        drawTriangle(item, dpad, direction, scale, path)
    } else {
        drawArmLabel(dpad, direction, face, paint, path)
    }
}

private fun DrawScope.drawArmLabel(
    dpad: Circle,
    direction: Pair<Float, Float>,
    face: ButtonFace,
    paint: Paint,
    path: Path,
) {
    val (dx, dy) = direction
    val distance = dpad.radius * ARM_LABEL_FRACTION
    drawFace(face, offsetOf(dpad.center.x + dx * distance, dpad.center.y + dy * distance), distance / 2, paint, path)
}

private fun DrawScope.drawArm(
    dpad: Circle,
    direction: Pair<Float, Float>,
    width: Float,
    color: Color,
    grow: Float,
) {
    val (dx, dy) = direction
    val length = dpad.radius
    val cx = dpad.center.x + dx * length / 2
    val cy = dpad.center.y + dy * length / 2
    var spanX = width
    var spanY = length
    if (dx != 0f) {
        spanX = length
        spanY = width
    }
    val halfWidth = spanX / 2 + grow
    val halfHeight = spanY / 2 + grow
    val topLeft = Offset(px(cx - halfWidth), px(cy - halfHeight))
    drawRect(color, topLeft, Size(px(halfWidth * 2), px(halfHeight * 2)))
}

private fun DrawScope.drawTriangle(
    item: DrawnControl,
    dpad: Circle,
    direction: Pair<Float, Float>,
    scale: Float,
    path: Path,
) {
    val (dx, dy) = direction
    val tip = 62f * scale
    val base = 44f * scale
    val half = 10f * scale
    path.reset()
    path.moveTo(px(dpad.center.x + dx * tip), px(dpad.center.y + dy * tip))
    path.lineTo(px(dpad.center.x + dx * base - dy * half), px(dpad.center.y + dy * base + dx * half))
    path.lineTo(px(dpad.center.x + dx * base + dy * half), px(dpad.center.y + dy * base - dx * half))
    path.close()
    drawPath(path, item.colors.ink)
}

/** Four pointed arms apart, each a pentagon whose point faces the centre. */
private fun DrawScope.drawSplit(
    item: DrawnControl,
    dpad: Circle,
    pressed: Set<PadButton>,
    paint: Paint,
    path: Path,
) {
    val radius = dpad.radius
    val halfWidth = radius * SPLIT_HALF_WIDTH
    val shoulder = radius * SPLIT_SHOULDER
    val tip = radius * SPLIT_TIP
    for ((button, direction) in ARMS) {
        path.reset()
        path.moveTo(armCorner(dpad.center, direction, across = -halfWidth, along = radius))
        path.lineTo(armCorner(dpad.center, direction, across = halfWidth, along = radius))
        path.lineTo(armCorner(dpad.center, direction, across = halfWidth, along = shoulder))
        path.lineTo(armCorner(dpad.center, direction, across = 0f, along = tip))
        path.lineTo(armCorner(dpad.center, direction, across = -halfWidth, along = shoulder))
        path.close()
        drawPath(path, fillOf(item.colors, button in pressed))
        drawPath(path, rim(button in pressed), style = Stroke(px(RIM_WIDTH_DP), join = StrokeJoin.Round))
        drawArmGlyph(item, item.armFaces[button], dpad, direction, radius / DPAD_ARM_LENGTH, paint, path)
    }
}

/** A corner of the arm pointing [direction] from [center], [across] to the side and [along] out, in pixels. */
private fun DrawScope.armCorner(
    center: Point,
    direction: Pair<Float, Float>,
    across: Float,
    along: Float,
): Offset {
    val (dx, dy) = direction
    return Offset(px(center.x + dx * along - dy * across), px(center.y + dy * along + dx * across))
}

/** Four round buttons around the centre of [dpad], one for each arm. */
private fun DrawScope.drawRoundCross(
    item: DrawnControl,
    dpad: Circle,
    pressed: Set<PadButton>,
    paint: Paint,
    path: Path,
) {
    for ((button, direction) in ARMS) {
        val (dx, dy) = direction
        val isPressed = button in pressed
        val factor = pressedFactor(isPressed)
        val distance = dpad.radius * C_BUTTON_DISTANCE
        val center = offsetOf(dpad.center.x + dx * distance, dpad.center.y + dy * distance)
        val radius = dpad.radius * C_BUTTON_RADIUS * factor
        drawCircle(fillOf(item.colors, isPressed), px(radius), center)
        drawCircle(rim(isPressed), px(radius), center, style = Stroke(px(RIM_WIDTH_DP)))
        val face = item.armFaces[button]
        if (face != null) {
            drawFace(face, center, radius, paint, path)
        }
    }
}

private fun labelSize(look: ControlLook): Float {
    if (look.isTriangle) {
        return TRIANGLE_LABEL_SIZE_SP
    }
    return LABEL_SIZE_SP
}

private fun pressedFactor(pressed: Boolean): Float {
    if (pressed) {
        return PRESSED_SCALE
    }
    return 1f
}

private fun fillOf(
    colors: DrawnPaint,
    pressed: Boolean,
): Color {
    if (pressed) {
        return colors.pressedFill
    }
    return colors.fill
}

private fun rim(pressed: Boolean): Color {
    if (pressed) {
        return Color.White
    }
    return RIM
}
