package dev.neolao.omniretro.game

import dev.neolao.omniretro.report.SpeedSample

/** The speeds of one recording, one per second played: pauses and rewinds leave no second behind. */
class SpeedLog {
    private val seconds = mutableListOf<SpeedSample>()
    private var fastForwardAtStart = false

    /** A copy: the log goes on while the report is written elsewhere. */
    val samples: List<SpeedSample> get() = seconds.toList()

    val secondCount: Int get() = seconds.size

    /** Measuring starts again, [fastForward] telling whether it is on: what the previous second ended in is forgotten. */
    fun begin(fastForward: Boolean) {
        fastForwardAtStart = fastForward
    }

    /** A second played: fast forward when it was on as the second began or as it ended; no second without a speed. */
    fun add(
        imagesPerSecond: Int?,
        fastForwardAtEnd: Boolean,
    ) {
        if (imagesPerSecond != null) {
            seconds.add(SpeedSample(seconds.size, imagesPerSecond, fastForwardAtStart || fastForwardAtEnd))
        }
        fastForwardAtStart = fastForwardAtEnd
    }
}
