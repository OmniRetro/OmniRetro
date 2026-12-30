package dev.neolao.omniretro.touch

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private const val MARGIN = 16f
private const val COLUMN_GAP = 8f
private const val PICTURE_GAP = 6f
private const val ROW_GAP = 6f
private const val PORTRAIT_FOOT = 30f
private const val SHOULDER_GAP = 8f
internal const val DPAD_SIZE = 144f
internal const val AB_DIAMETER = 64f
private const val AB_ZONE_RADIUS = 20f
internal const val YPAD_SIZE = 96f
internal const val SHOULDER_WIDTH = 88f
internal const val SHOULDER_HEIGHT = 44f
private const val SHOULDER_STEP = SHOULDER_HEIGHT + SHOULDER_GAP
internal const val PILL_WIDTH = 72f
internal const val PILL_HEIGHT = 32f
private const val PILL_GAP = 8f
const val MAX_SCALE = 1f
const val MIN_SCALE = 0.75f

/** The scale never goes under it, however low the window: a control must stay large enough to press and to save. */
const val LOWEST_SCALE = 0.5f

/**
 * What a system's touch controls need to know about its picture: its aspect, or null to fill the room left; and
 * whether the picture holds a touch area ([keepClear]) that the default controls stay below in portrait. In
 * landscape the picture is as large as its shape allows and the controls are drawn over it.
 */
data class TouchLayout(
    val pictureAspect: Float?,
    val keepClear: Boolean = false,
) {
    companion object {
        val GBA = TouchLayout(pictureAspect = 3f / 2f, keepClear = false)
        val FILL = TouchLayout(pictureAspect = null, keepClear = false)
    }
}

/** The size of the area that holds the picture and the controls, in dp. */
data class ContentSize(
    val width: Float,
    val height: Float,
)

/** The system gesture insets to keep controls out of, in dp. */
data class Insets(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/**
 * Where the picture and each control sit, in dp, in the content area. [scale] is the base factor of the default
 * controls (1 down to 0.75, less on a very low screen); the menu button keeps its 48 dp. [abSpot] is where a finger presses both A and B: null
 * while they are too far apart.
 */
data class TouchPlacement(
    val picture: Rect,
    val scale: Float,
    val landscape: Boolean,
    val controls: Map<TouchControl, Shape>,
) {
    val abSpot: Circle? = abSpotOf(controls[TouchControl.A], controls[TouchControl.B])
}

/** The edge gap under which A and B still share a spot, as a fraction of their mean radius. */
private const val AB_MAX_GAP_RATIO = 0.75f

private fun abSpotOf(
    a: Shape?,
    b: Shape?,
): Circle? {
    if (a == null || b == null) {
        return null
    }
    val radius = (a.bounds.width + b.bounds.width) / 4
    val gap = hypot(a.center.x - b.center.x, a.center.y - b.center.y) - 2 * radius
    if (gap > radius * AB_MAX_GAP_RATIO) {
        return null
    }
    val middle = Point((a.center.x + b.center.x) / 2, (a.center.y + b.center.y) / 2)
    return Circle(middle, radius * AB_ZONE_RADIUS / (AB_DIAMETER / 2))
}

private fun footMargin(landscape: Boolean): Float {
    if (landscape) {
        return MARGIN
    }
    return PORTRAIT_FOOT
}

private class Frame(
    val content: ContentSize,
    val insets: Insets,
    val arrangement: Arrangement,
    val pad: List<TouchControl.Default>,
) {
    val landscape: Boolean = content.width > content.height

    /** The area's edges in the margin: the controls stand in from them. */
    val left: Float = insets.left + MARGIN
    val right: Float = content.width - insets.right - MARGIN
    val top: Float = insets.top + MARGIN
    private val foot: Float = insets.bottom + footMargin(landscape)

    /** The middle of the bottom row: Start, Select and the menu button. */
    val rowY: Float = content.height - foot - ACTION_DIAMETER / 2

    /** The line the clusters stand on, a little above the bottom row. */
    val base: Float = content.height - foot - ACTION_DIAMETER - ROW_GAP

    /** Whether the shoulder rows share the top edge: in a landscape too short to hold one under the other. */
    val shouldersInOneRow: Boolean = landscape && landscapeHeightScale(arrangement.shoulders.size) < MIN_SCALE

    /** The scale at which the highest control of a half stays under [rows] shoulder rows on the top edge. */
    fun landscapeHeightScale(rows: Int): Float {
        val shoulders = max(0f, rows * SHOULDER_STEP - SHOULDER_GAP)
        return (base - top - PICTURE_GAP) / (arrangement.clusterTop + shoulders)
    }

    /**
     * The smallest scale in landscape: under [MIN_SCALE], down to [LOWEST_SCALE], only when the clusters would touch
     * even one shoulder row.
     */
    fun smallestLandscapeScale(): Float {
        val rows = min(1, arrangement.shoulders.size)
        return landscapeHeightScale(rows).coerceIn(LOWEST_SCALE, MIN_SCALE)
    }
}

/**
 * Splits the content area between the picture and the controls of the pad [padId], placed as the original controller
 * has them (see [arrangementOf]), with the menu button in the bottom row. An id with no pad has no controls. The
 * orientation is landscape when the area is wider than tall.
 *
 * Portrait: the picture takes the full width at the top; the controls stand at the bottom, the shoulder rows right
 * over the clusters, Start, Select and the menu button in a row under them. The scale is the room left below the
 * picture over the controls' height, and stops the two halves from touching, kept between 1 and 0.75.
 *
 * Landscape: the picture is as large as the area allows, centred; each half of the pad stays at its own edge and may
 * overhang the picture, which keeps its size; the shoulders are on the top edge, two rows of them side by side when the
 * height is short, and Start, Select and the menu button where [LandscapePills] says. The scale is the room beside the picture over the width of a
 * D-pad or the room in height, kept between 1 and 0.75, or less on a screen too low for the clusters at 0.75.
 *
 * A picture with no aspect fills the room the controls leave at their smallest scale.
 */
fun splitScreen(
    content: ContentSize,
    insets: Insets,
    layout: TouchLayout,
    padId: String,
): TouchPlacement {
    val arrangement = arrangementOf(padId)
    val pad = padOf(padId)
    if (arrangement == null || pad == null) {
        return withoutControls(content, layout)
    }
    val frame = Frame(content, insets, arrangement, pad)
    if (frame.landscape) {
        return splitLandscape(frame, layout)
    }
    return splitPortrait(frame, layout)
}

private fun withoutControls(
    content: ContentSize,
    layout: TouchLayout,
): TouchPlacement {
    val landscape = content.width > content.height
    return TouchPlacement(pictureAlone(content, layout.pictureAspect), MAX_SCALE, landscape, emptyMap())
}

private fun pictureAlone(
    content: ContentSize,
    aspect: Float?,
): Rect {
    if (aspect == null) {
        return Rect(0f, 0f, content.width, content.height)
    }
    if (content.width > content.height) {
        return centredPicture(content, aspect)
    }
    return Rect(0f, 0f, content.width, content.width / aspect)
}

private fun centredPicture(
    content: ContentSize,
    aspect: Float,
): Rect {
    val width = min(content.width, content.height * aspect)
    val height = width / aspect
    val left = (content.width - width) / 2
    val top = (content.height - height) / 2
    return Rect(left, top, left + width, top + height)
}

private fun splitPortrait(
    frame: Frame,
    layout: TouchLayout,
): TouchPlacement {
    val content = frame.content
    val stack = frame.arrangement.clusterTop + frame.arrangement.shoulders.size * SHOULDER_STEP
    val highestAtSmallest = frame.base - stack * MIN_SCALE - PICTURE_GAP
    val aspect = layout.pictureAspect
    if (aspect == null) {
        return place(frame, Rect(0f, 0f, content.width, highestAtSmallest), MIN_SCALE)
    }
    var height = content.width / aspect
    if (layout.keepClear) {
        height = min(height, highestAtSmallest)
    }
    val width = height * aspect
    val left = (content.width - width) / 2
    val picture = Rect(left, 0f, left + width, height)
    val roomScale = (frame.base - height - PICTURE_GAP) / stack
    val scale = min(roomScale, portraitWidthScale(frame)).coerceIn(MIN_SCALE, MAX_SCALE)
    return place(frame, picture, scale)
}

/** The scale at which the two halves of the pad, which reach in from both edges, stay [COLUMN_GAP] apart. */
private fun portraitWidthScale(frame: Frame): Float {
    val arrangement = frame.arrangement
    val room = frame.right - frame.left - COLUMN_GAP
    val reach = arrangement.leftReach + arrangement.rightReach - 2 * MARGIN
    return room / reach
}

private fun splitLandscape(
    frame: Frame,
    layout: TouchLayout,
): TouchPlacement {
    val content = frame.content
    val aspect = layout.pictureAspect
    val smallest = frame.smallestLandscapeScale()
    if (aspect == null) {
        val side = DPAD_SIZE * smallest + COLUMN_GAP
        return place(frame, Rect(frame.left + side, 0f, frame.right - side, content.height), smallest)
    }
    val picture = centredPicture(content, aspect)
    val room = min(picture.left - frame.left, frame.right - picture.right) - COLUMN_GAP
    val heightScale = frame.landscapeHeightScale(frame.arrangement.shoulders.size)
    val scale = min(room / DPAD_SIZE, heightScale).coerceIn(smallest, MAX_SCALE)
    return place(frame, picture, scale)
}

private fun place(
    frame: Frame,
    picture: Rect,
    scale: Float,
): TouchPlacement {
    val arrangement = frame.arrangement
    val shapes = mutableMapOf<TouchControl, Shape>()
    for (spot in arrangement.left) {
        shapes[spot.control] = spotShape(frame, spot, scale, onLeft = true)
    }
    for (spot in arrangement.right) {
        shapes[spot.control] = spotShape(frame, spot, scale, onLeft = false)
    }
    shapes += shoulderShapes(frame, scale)
    shapes += bottomRowShapes(frame, scale)
    val controls = LinkedHashMap<TouchControl, Shape>()
    for (control in frame.pad) {
        controls[control] = shapes.getValue(control)
    }
    controls[MENU_BUTTON] = shapes.getValue(MENU_BUTTON)
    return TouchPlacement(picture, scale, frame.landscape, controls)
}

/** The distance from the edge of the area to the centre of a spot at [scale]: the margin does not shrink. */
private fun fromEdge(
    x: Float,
    scale: Float,
): Float = MARGIN + (x - MARGIN) * scale

private fun spotShape(
    frame: Frame,
    spot: Spot,
    scale: Float,
    onLeft: Boolean,
): Shape {
    var x = frame.insets.left + fromEdge(spot.x, scale)
    if (!onLeft) {
        x = frame.content.width - frame.insets.right - fromEdge(spot.x, scale)
    }
    val centre = Point(x, frame.base - spot.up * scale)
    return spot.control.shapeAround(centre, spot.share * scale)
}

private fun shoulderShapes(
    frame: Frame,
    scale: Float,
): Map<TouchControl, Shape> {
    val rows = frame.arrangement.shoulders
    val shapes = mutableMapOf<TouchControl, Shape>()
    if (frame.shouldersInOneRow) {
        for ((column, control) in rows.mapNotNull { it.left }.withIndex()) {
            shapes[control] = shoulderShape(frame, control, onLeft = true, column = column, row = 0, scale = scale)
        }
        for ((column, control) in rows.mapNotNull { it.right }.withIndex()) {
            shapes[control] = shoulderShape(frame, control, onLeft = false, column = column, row = 0, scale = scale)
        }
        return shapes
    }
    for ((index, row) in rows.withIndex()) {
        if (row.left != null) {
            shapes[row.left] = shoulderShape(frame, row.left, onLeft = true, column = 0, row = index, scale = scale)
        }
        if (row.right != null) {
            shapes[row.right] = shoulderShape(frame, row.right, onLeft = false, column = 0, row = index, scale = scale)
        }
    }
    return shapes
}

/** The shoulder [control] in the row [row] (0 is the top one), the [column]th from its edge of the screen. */
private fun shoulderShape(
    frame: Frame,
    control: TouchControl.Default,
    onLeft: Boolean,
    column: Int,
    row: Int,
    scale: Float,
): Shape {
    val fromMargin = (SHOULDER_WIDTH / 2 + (SHOULDER_WIDTH + SHOULDER_GAP) * column) * scale
    var x = frame.left + fromMargin
    if (!onLeft) {
        x = frame.right - fromMargin
    }
    return control.shapeAround(Point(x, shoulderY(frame, row, scale)), scale)
}

/** The middle of the shoulder row [index] (0 is the top one): on the top edge in landscape, else over the clusters. */
private fun shoulderY(
    frame: Frame,
    index: Int,
    scale: Float,
): Float {
    val half = SHOULDER_HEIGHT / 2
    if (frame.landscape) {
        return frame.top + (half + SHOULDER_STEP * index) * scale
    }
    val rowsBelow = frame.arrangement.shoulders.size - 1 - index
    return frame.base - (frame.arrangement.clusterTop + SHOULDER_GAP + half + SHOULDER_STEP * rowsBelow) * scale
}

/** Where the bottom row's controls stand: the x of each centre, Start perhaps higher. */
private class BottomRow(
    val select: Float?,
    val start: Float,
    val menu: Float,
    val startY: Float,
)

private fun bottomRowShapes(
    frame: Frame,
    scale: Float,
): Map<TouchControl, Shape> {
    val row = rowOf(frame, scale)
    val shapes = mutableMapOf<TouchControl, Shape>()
    shapes[TouchControl.Start] = TouchControl.Start.shapeAround(Point(row.start, row.startY), scale)
    if (row.select != null) {
        shapes[TouchControl.Select] = TouchControl.Select.shapeAround(Point(row.select, frame.rowY), scale)
    }
    shapes[MENU_BUTTON] = MENU_BUTTON.shapeAround(Point(row.menu, frame.rowY), 1f)
    return shapes
}

private fun rowOf(
    frame: Frame,
    scale: Float,
): BottomRow {
    if (frame.landscape) {
        return landscapeRow(frame, scale)
    }
    return portraitRow(frame, scale)
}

/** Select, the menu button and Start in a row centred on the screen; without Select the menu button and Start are the group centred. */
private fun portraitRow(
    frame: Frame,
    scale: Float,
): BottomRow {
    val middle = frame.content.width / 2
    val pill = PILL_WIDTH * scale
    val gap = PILL_GAP * scale
    if (TouchControl.Select in frame.pad) {
        val offset = ACTION_DIAMETER / 2 + gap + pill / 2
        return BottomRow(middle - offset, middle + offset, middle, frame.rowY)
    }
    val groupLeft = middle - (ACTION_DIAMETER + gap + pill) / 2
    return BottomRow(null, groupLeft + ACTION_DIAMETER + gap + pill / 2, groupLeft + ACTION_DIAMETER / 2, frame.rowY)
}

private fun landscapeRow(
    frame: Frame,
    scale: Float,
): BottomRow {
    val pill = PILL_WIDTH * scale
    val gap = PILL_GAP * scale
    val menuAtEdge = frame.left + ACTION_DIAMETER / 2
    when (val pills = frame.arrangement.pills) {
        LandscapePills.Sides -> return sidesRow(frame, scale)
        LandscapePills.BothLeft -> {
            val start = frame.left + pill + gap + pill / 2
            val menu = frame.left + 2 * (pill + gap) + ACTION_DIAMETER / 2
            return BottomRow(frame.left + pill / 2, start, menu, frame.rowY)
        }
        LandscapePills.BothRight -> {
            val start = frame.right - pill - gap - pill / 2
            return BottomRow(frame.right - pill / 2, start, menuAtEdge, frame.rowY)
        }
        is LandscapePills.StartAbove -> {
            val start = frame.content.width - frame.insets.right - fromEdge(pills.x, scale)
            return BottomRow(null, start, menuAtEdge, frame.base - pills.up * scale)
        }
    }
}

private fun sidesRow(
    frame: Frame,
    scale: Float,
): BottomRow {
    val pill = PILL_WIDTH * scale
    val start = frame.right - pill / 2
    if (TouchControl.Select !in frame.pad) {
        return BottomRow(null, start, frame.left + ACTION_DIAMETER / 2, frame.rowY)
    }
    val menu = frame.left + pill + PILL_GAP * scale + ACTION_DIAMETER / 2
    return BottomRow(frame.left + pill / 2, start, menu, frame.rowY)
}
