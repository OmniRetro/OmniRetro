package dev.neolao.omniretro.game

import com.swordfish.libretrodroid.Variable
import dev.neolao.omniretro.options.CoreOption
import dev.neolao.omniretro.report.ChangedOption
import org.junit.Assert.assertEquals
import org.junit.Test

class ChangedOptionsTest {
    private val resolution = CoreOption("res", "Resolution", listOf("1x", "2x", "4x"), "1x")
    private val frameSkip = CoreOption("skip", "Frame skip", listOf("off", "on"), "off")
    private val serial = CoreOption("serial", "Serial", emptyList(), "abc")

    @Test
    fun `an option at the core default is left out`() {
        assertEquals(emptyList<ChangedOption>(), changedOptions(listOf(resolution), mapOf("res" to "1x")))
    }

    @Test
    fun `an option whose current value is not the core default is listed with its label key and value`() {
        assertEquals(
            listOf(ChangedOption("Resolution", "res", "4x")),
            changedOptions(listOf(resolution), mapOf("res" to "4x")),
        )
    }

    @Test
    fun `a value the app sets on its own that differs from the core default is listed too`() {
        val listed = changedOptions(listOf(resolution, frameSkip), mapOf("res" to "1x", "skip" to "on"))
        assertEquals(listOf(ChangedOption("Frame skip", "skip", "on")), listed)
    }

    @Test
    fun `an option without a value list is never listed whatever its value`() {
        assertEquals(emptyList<ChangedOption>(), changedOptions(listOf(serial), mapOf("serial" to "xyz")))
    }

    @Test
    fun `an option the core did not give a value for is left out`() {
        assertEquals(emptyList<ChangedOption>(), changedOptions(listOf(resolution), emptyMap()))
    }

    @Test
    fun `the options keep the order the core declares them in`() {
        val listed = changedOptions(listOf(frameSkip, resolution), mapOf("res" to "2x", "skip" to "on"))
        assertEquals(listOf("skip", "res"), listed.map { it.key })
    }

    @Test
    fun `the current values are read from the variables of the core by key`() {
        val variables = arrayOf(Variable("res", "2x", "Resolution; 1x|2x"), Variable("serial", "abc", "Serial"))
        assertEquals(mapOf("res" to "2x", "serial" to "abc"), currentValues(variables))
    }

    @Test
    fun `a variable without key or value is left out of the current values`() {
        val variables = arrayOf(Variable(null, "x", ""), Variable("a", null, ""), Variable("b", "1", ""))
        assertEquals(mapOf("b" to "1"), currentValues(variables))
    }

    @Test
    fun `the tracked settings are every option with a value list by label and key, then the picture`() {
        val tracked =
            trackedSettings(
                listOf(resolution, serial, frameSkip),
                mapOf("res" to "2x", "serial" to "abc", "skip" to "off"),
                "crt",
            )
        assertEquals(
            listOf("Resolution (res)" to "2x", "Frame skip (skip)" to "off", "Picture" to "crt"),
            tracked.toList(),
        )
    }

    @Test
    fun `a tracked option the core gave no value for is left out`() {
        assertEquals(
            listOf("Picture" to "sharp"),
            trackedSettings(listOf(resolution), emptyMap(), "sharp").toList(),
        )
    }
}
