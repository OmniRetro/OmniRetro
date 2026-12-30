package dev.neolao.omniretro.touch

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin

/** A position in dp, x to the right and y downwards. */
data class Point(
    val x: Float,
    val y: Float,
)

/** A control's outline in dp. */
sealed interface Shape {
    val center: Point
    val bounds: Rect

    fun contains(point: Point): Boolean
}

/** A rectangle in dp. */
data class Rect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) : Shape {
    override val bounds: Rect get() = this
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    override val center: Point get() = Point((left + right) / 2, (top + bottom) / 2)

    override fun contains(point: Point): Boolean = point.x in left..right && point.y in top..bottom

    /** This rectangle grown around its centre to be at least [minimum] wide and tall. */
    fun atLeast(minimum: Float): Rect {
        val growX = maxOf(0f, minimum - width) / 2
        val growY = maxOf(0f, minimum - height) / 2
        return Rect(left - growX, top - growY, right + growX, bottom + growY)
    }
}

/** A circle in dp. */
data class Circle(
    override val center: Point,
    val radius: Float,
) : Shape {
    override val bounds: Rect get() = Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius)

    override fun contains(point: Point): Boolean = hypot(point.x - center.x, point.y - center.y) <= radius
}

/** The way a [Kidney] bulges: to the right, or upwards. */
enum class Bulge(
    val dx: Float,
    val dy: Float,
) {
    Right(1f, 0f),
    Up(0f, -1f),
}

/** Where each of the four round C buttons is and how large, as shares of the radius of their cross: they fill it to its edge and never overlap. */
internal const val C_BUTTON_DISTANCE = 0.6f
internal const val C_BUTTON_RADIUS = 0.4f

/** The half-angle, in degrees, of the arc a [Kidney] follows. */
const val KIDNEY_HALF_ANGLE = 38.0

/** The share of its nominal size a GameCube X or Y is drawn at by default: the size its former round button had. */
internal const val KIDNEY_SHARE = 0.75f

/** The arc radius and half thickness of a [Kidney] at its nominal size, in dp: 42 and 17 at [KIDNEY_SHARE]. */
private const val KIDNEY_RADIUS = 42f / KIDNEY_SHARE
private const val KIDNEY_HALF_THICKNESS = 17f / KIDNEY_SHARE

private val KIDNEY_HALF_RADIANS = Math.toRadians(KIDNEY_HALF_ANGLE)
private val KIDNEY_COS = cos(KIDNEY_HALF_RADIANS).toFloat()
private val KIDNEY_SIN = sin(KIDNEY_HALF_RADIANS).toFloat()

/**
 * A band of [halfThickness] on each side of an arc of [radius] around [origin], with a round end: a kidney. The arc
 * reaches [KIDNEY_HALF_ANGLE] degrees on each side of the direction of the [bulge].
 */
data class Kidney(
    val origin: Point,
    val bulge: Bulge,
    val radius: Float,
    val halfThickness: Float,
) : Shape {
    /** The bounds' centre, half way between the back of the ends and the front of the arc. */
    override val center: Point get() = pointAt(radius * (1 + KIDNEY_COS) / 2, 0f)

    /** The middle of the band, where its label goes. */
    val bandMiddle: Point get() = pointAt(radius, 0f)

    override val bounds: Rect
        get() {
            val back = pointAt(radius * KIDNEY_COS - halfThickness, 0f)
            val front = pointAt(radius + halfThickness, 0f)
            val across = radius * KIDNEY_SIN + halfThickness
            val side = pointAt(radius * KIDNEY_COS, across)
            val otherSide = pointAt(radius * KIDNEY_COS, -across)
            return Rect(
                minOf(back.x, front.x, side.x, otherSide.x),
                minOf(back.y, front.y, side.y, otherSide.y),
                maxOf(back.x, front.x, side.x, otherSide.x),
                maxOf(back.y, front.y, side.y, otherSide.y),
            )
        }

    override fun contains(point: Point): Boolean {
        val dx = point.x - origin.x
        val dy = point.y - origin.y
        val along = dx * bulge.dx + dy * bulge.dy
        val across = dx * -bulge.dy + dy * bulge.dx
        if (abs(atan2(across, along)) <= KIDNEY_HALF_RADIANS) {
            return abs(hypot(along, across) - radius) <= halfThickness
        }
        val endAcross = radius * KIDNEY_SIN * sign(across)
        return hypot(along - radius * KIDNEY_COS, across - endAcross) <= halfThickness
    }

    /** This band [by] dp thicker on each side. */
    fun grown(by: Float): Kidney = copy(halfThickness = halfThickness + by)

    private fun pointAt(
        along: Float,
        across: Float,
    ): Point =
        Point(
            origin.x + along * bulge.dx - across * bulge.dy,
            origin.y + along * bulge.dy + across * bulge.dx,
        )
}

/** The kidney bulging toward [bulge] whose bounds are centred on [center], at [size] times its nominal size. */
internal fun kidneyAround(
    center: Point,
    size: Float,
    bulge: Bulge,
): Kidney {
    val radius = KIDNEY_RADIUS * size
    val shift = radius * (1 + KIDNEY_COS) / 2
    val origin = Point(center.x - shift * bulge.dx, center.y - shift * bulge.dy)
    return Kidney(origin, bulge, radius, KIDNEY_HALF_THICKNESS * size)
}

/** The bounds of the kidney bulging toward [bulge] at its nominal size. */
internal fun nominalKidney(bulge: Bulge): Rect = kidneyAround(Point(0f, 0f), 1f, bulge).bounds

/** How far the middle of a band drawn at [KIDNEY_SHARE] is from the centre of its bounds, in dp. */
internal val KIDNEY_MIDDLE_SHIFT: Float = kidneyAround(Point(0f, 0f), KIDNEY_SHARE, Bulge.Right).bandMiddle.x
