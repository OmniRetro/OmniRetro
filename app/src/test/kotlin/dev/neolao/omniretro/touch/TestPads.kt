package dev.neolao.omniretro.touch

import dev.neolao.omniretro.display.DsLayout
import dev.neolao.omniretro.rom.KNOWN_SYSTEMS
import kotlin.math.hypot

/** The GBA pad, the one the layout tests were written for. */
internal val GBA_PAD: List<TouchControl.Default> = padOf("gba")!!

/** Every pad id: the known systems and the vertical variants of the consoles that have one. */
internal val KNOWN_PADS: List<String> = KNOWN_SYSTEMS.flatMap { padIdsOf(it) }

/** Every pad id with controls: the known systems, their vertical variants and each screen layout of the two-screen consoles. */
internal val ALL_PAD_IDS: List<String> =
    (KNOWN_PADS + listOf("nds", "3ds").flatMap { system -> DsLayout.entries.map { dsPadId(system, it) } })
        .filter { padOf(it) != null }
        .distinct()

internal fun overlap(
    a: Shape,
    b: Shape,
): Boolean {
    if (a is Kidney || b is Kidney) {
        return sampledOverlap(a, b)
    }
    if (a is Circle && b is Circle) {
        return hypot(a.center.x - b.center.x, a.center.y - b.center.y) < a.radius + b.radius - TOLERANCE
    }
    if (a is Circle && b is Rect) {
        return circleOverlapsRect(a, b)
    }
    if (a is Rect && b is Circle) {
        return circleOverlapsRect(b, a)
    }
    val first = a.bounds
    val second = b.bounds
    return first.left < second.right - TOLERANCE &&
        second.left < first.right - TOLERANCE &&
        first.top < second.bottom - TOLERANCE &&
        second.top < first.bottom - TOLERANCE
}

private const val TOLERANCE = 0.01f

private fun circleOverlapsRect(
    circle: Circle,
    rect: Rect,
): Boolean {
    val x = circle.center.x.coerceIn(rect.left, rect.right)
    val y = circle.center.y.coerceIn(rect.top, rect.bottom)
    return hypot(circle.center.x - x, circle.center.y - y) < circle.radius - TOLERANCE
}

private const val SAMPLE_STEP = 0.25f

/** Whether a point of a grid over the first shape's bounds lies in both shapes: a band has no simple overlap test. */
private fun sampledOverlap(
    a: Shape,
    b: Shape,
): Boolean {
    val bounds = a.bounds
    var x = bounds.left
    while (x <= bounds.right) {
        var y = bounds.top
        while (y <= bounds.bottom) {
            val point = Point(x, y)
            if (a.contains(point) && b.contains(point)) {
                return true
            }
            y += SAMPLE_STEP
        }
        x += SAMPLE_STEP
    }
    return false
}
