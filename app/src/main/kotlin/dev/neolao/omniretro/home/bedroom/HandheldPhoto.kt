package dev.neolao.omniretro.home.bedroom

import kotlin.math.atan2

/** A point of a photo, as shares of its width and height. */
data class Corner(
    val x: Float,
    val y: Float,
)

/** Where a screen is on a photo; the console is seen at an angle. */
data class ScreenCorners(
    val topLeft: Corner,
    val topRight: Corner,
    val bottomRight: Corner,
    val bottomLeft: Corner,
) {
    val all: List<Corner> get() = listOf(topLeft, topRight, bottomRight, bottomLeft)
}

/** How a handheld stands in the room. */
enum class HandheldShape {
    /** Taller than wide: it stands behind the furniture, so that its screen is large. */
    Upright,
    Wide,

    /** Two screens, one above the other. */
    Folding,
}

/** The photo of a handheld console, [width] by [height] pixels, and its [screens] from top to bottom. */
data class HandheldPhoto(
    val width: Int,
    val height: Int,
    val screens: List<ScreenCorners>,
    /** The width of the lower screen, as a share of the upper one's. */
    val lowerWidth: Float = 1f,
) {
    val shape: HandheldShape
        get() {
            if (screens.size > 1) {
                return HandheldShape.Folding
            }
            if (height > width) {
                return HandheldShape.Upright
            }
            return HandheldShape.Wide
        }

    /** The middle of its screens. */
    val centre: Corner
        get() {
            val corners = screens.flatMap { it.all }
            return Corner(
                corners.map { it.x }.average().toFloat(),
                corners.map { it.y }.average().toFloat(),
            )
        }

    /** How far the photo is turned clockwise, in degrees, by the top edge of its first screen. */
    val tilt: Float
        get() {
            val screen = screens.first()
            val across = (screen.topRight.x - screen.topLeft.x) * width
            val down = (screen.topRight.y - screen.topLeft.y) * height
            return Math.toDegrees(atan2(down, across).toDouble()).toFloat()
        }

    /** Whether a picture [ratio] times as wide as high holds both screens, one above the other. */
    fun isStacked(ratio: Float): Boolean = screens.size > 1 && ratio < 1f
}

/** The photos of `assets/consoles`, measured on them. */
internal val HANDHELD_PHOTOS: Map<String, HandheldPhoto> =
    mapOf(
        "gb" to
            HandheldPhoto(
                494,
                600,
                listOf(
                    ScreenCorners(
                        Corner(0.451f, 0.133f),
                        Corner(0.766f, 0.221f),
                        Corner(0.656f, 0.462f),
                        Corner(0.341f, 0.383f),
                    ),
                ),
            ),
        "gbc" to
            HandheldPhoto(
                434,
                600,
                listOf(
                    ScreenCorners(
                        Corner(0.4194f, 0.1117f),
                        Corner(0.7903f, 0.195f),
                        Corner(0.6797f, 0.465f),
                        Corner(0.3157f, 0.3733f),
                    ),
                ),
            ),
        "gba" to
            HandheldPhoto(
                800,
                522,
                listOf(
                    ScreenCorners(
                        Corner(0.38f, 0.182f),
                        Corner(0.745f, 0.3774f),
                        Corner(0.6275f, 0.7146f),
                        Corner(0.2562f, 0.5038f),
                    ),
                ),
            ),
        "nds" to
            HandheldPhoto(
                660,
                600,
                listOf(
                    ScreenCorners(
                        Corner(0.4682f, 0.08f),
                        Corner(0.8106f, 0.15f),
                        Corner(0.7061f, 0.4633f),
                        Corner(0.3621f, 0.3867f),
                    ),
                    ScreenCorners(
                        Corner(0.3621f, 0.5133f),
                        Corner(0.6667f, 0.5833f),
                        Corner(0.5561f, 0.795f),
                        Corner(0.2515f, 0.7217f),
                    ),
                ),
            ),
        "3ds" to
            HandheldPhoto(
                662,
                600,
                listOf(
                    ScreenCorners(
                        Corner(0.4033f, 0.1033f),
                        Corner(0.8202f, 0.2017f),
                        Corner(0.7296f, 0.485f),
                        Corner(0.3097f, 0.3767f),
                    ),
                    ScreenCorners(
                        Corner(0.3218f, 0.4967f),
                        Corner(0.6541f, 0.585f),
                        Corner(0.5438f, 0.835f),
                        Corner(0.2039f, 0.735f),
                    ),
                ),
                lowerWidth = 0.8f,
            ),
        "gg" to
            HandheldPhoto(
                800,
                484,
                listOf(
                    ScreenCorners(
                        Corner(0.36f, 0.15f),
                        Corner(0.679f, 0.221f),
                        Corner(0.645f, 0.62f),
                        Corner(0.326f, 0.534f),
                    ),
                ),
            ),
        "lynx" to
            HandheldPhoto(
                800,
                460,
                listOf(
                    ScreenCorners(
                        Corner(0.4138f, 0.2522f),
                        Corner(0.6687f, 0.3652f),
                        Corner(0.6025f, 0.6087f),
                        Corner(0.345f, 0.4783f),
                    ),
                ),
            ),
        "ngp" to
            HandheldPhoto(
                800,
                567,
                listOf(
                    ScreenCorners(
                        Corner(0.4088f, 0.1481f),
                        Corner(0.7288f, 0.2804f),
                        Corner(0.5962f, 0.6631f),
                        Corner(0.2712f, 0.5168f),
                    ),
                ),
            ),
        "ngc" to
            HandheldPhoto(
                800,
                577,
                listOf(
                    ScreenCorners(
                        Corner(0.3962f, 0.1906f),
                        Corner(0.7013f, 0.3102f),
                        Corner(0.59f, 0.6863f),
                        Corner(0.2775f, 0.5546f),
                    ),
                ),
            ),
        "ws" to
            HandheldPhoto(
                800,
                566,
                listOf(
                    ScreenCorners(
                        Corner(0.3825f, 0.212f),
                        Corner(0.7625f, 0.3516f),
                        Corner(0.6538f, 0.7261f),
                        Corner(0.2687f, 0.5654f),
                    ),
                ),
            ),
        "wsc" to
            HandheldPhoto(
                800,
                547,
                listOf(
                    ScreenCorners(
                        Corner(0.3575f, 0.181f),
                        Corner(0.7675f, 0.3419f),
                        Corner(0.6538f, 0.7294f),
                        Corner(0.24f, 0.5484f),
                    ),
                ),
            ),
        "psp" to
            HandheldPhoto(
                800,
                438,
                listOf(
                    ScreenCorners(
                        Corner(0.2888f, 0.0548f),
                        Corner(0.8163f, 0.2717f),
                        Corner(0.7025f, 0.7763f),
                        Corner(0.165f, 0.5434f),
                    ),
                ),
            ),
    )
