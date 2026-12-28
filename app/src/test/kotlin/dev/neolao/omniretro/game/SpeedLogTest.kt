package dev.neolao.omniretro.game

import dev.neolao.omniretro.report.SpeedSample
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeedLogTest {
    private fun logBeginningWith(fastForward: Boolean): SpeedLog {
        val log = SpeedLog()
        log.begin(fastForward = fastForward)
        return log
    }

    @Test
    fun `a new log holds no sample`() {
        assertEquals(emptyList<SpeedSample>(), SpeedLog().samples)
    }

    @Test
    fun `each added speed is the next second of play from zero`() {
        val log = logBeginningWith(false)
        log.add(60, fastForwardAtEnd = false)
        log.add(48, fastForwardAtEnd = false)
        log.add(59, fastForwardAtEnd = false)
        assertEquals(
            listOf(SpeedSample(0, 60, false), SpeedSample(1, 48, false), SpeedSample(2, 59, false)),
            log.samples,
        )
        assertEquals(3, log.secondCount)
    }

    @Test
    fun `a second is fast forward when it was on as it ended`() {
        val log = logBeginningWith(false)
        log.add(60, fastForwardAtEnd = false)
        log.add(120, fastForwardAtEnd = true)
        assertEquals(listOf(false, true), log.samples.map { it.fastForward })
    }

    @Test
    fun `a second is fast forward when it was on as it began`() {
        val log = logBeginningWith(false)
        log.add(120, fastForwardAtEnd = true)
        log.add(60, fastForwardAtEnd = false)
        log.add(60, fastForwardAtEnd = false)
        assertEquals(listOf(true, true, false), log.samples.map { it.fastForward })
    }

    @Test
    fun `measuring that starts again with fast forward on makes its first second fast forward`() {
        val log = logBeginningWith(false)
        log.add(60, fastForwardAtEnd = false)
        log.begin(fastForward = true)
        log.add(60, fastForwardAtEnd = false)
        assertEquals(listOf(false, true), log.samples.map { it.fastForward })
    }

    @Test
    fun `measuring that starts again forgets the state the previous second ended in`() {
        val log = logBeginningWith(false)
        log.add(120, fastForwardAtEnd = true)
        log.begin(fastForward = false)
        log.add(60, fastForwardAtEnd = false)
        assertEquals(listOf(true, false), log.samples.map { it.fastForward })
    }

    @Test
    fun `a missing speed adds no second but the next one began with the state it ended in`() {
        val log = logBeginningWith(false)
        log.add(null, fastForwardAtEnd = true)
        log.add(60, fastForwardAtEnd = false)
        assertEquals(listOf(SpeedSample(0, 60, true)), log.samples)
    }

    @Test
    fun `the samples read earlier do not change when more are added`() {
        val log = logBeginningWith(false)
        log.add(60, fastForwardAtEnd = false)
        val before = log.samples
        log.add(30, fastForwardAtEnd = false)
        assertEquals(1, before.size)
        assertEquals(2, log.samples.size)
    }
}
