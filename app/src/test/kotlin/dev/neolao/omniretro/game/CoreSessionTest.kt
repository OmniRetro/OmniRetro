package dev.neolao.omniretro.game

import com.swordfish.libretrodroid.Controller
import com.swordfish.libretrodroid.RetroException
import com.swordfish.libretrodroid.session.SessionConfig
import dev.neolao.omniretro.rom.Core
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CoreSessionTest {
    @Test
    fun `a failed serialize, an empty array, gives no bytes`() {
        assertNull(nonEmptyOrNull(ByteArray(0)))
    }

    @Test
    fun `a serialized state is kept as it is`() {
        assertArrayEquals(byteArrayOf(7, 0, 9), nonEmptyOrNull(byteArrayOf(7, 0, 9)))
    }

    @Test
    fun `the Dolphin and Flycast states are large`() {
        assertTrue(hasLargeStates(Core.DOLPHIN))
        assertTrue(hasLargeStates(Core.FLYCAST))
    }

    @Test
    fun `the PlayStation 2 states are large too`() {
        assertTrue(hasLargeStates(Core.ARMSX2))
        assertTrue(hasLargeStates(Core.PCEE2))
    }

    @Test
    fun `the states of every other core are not large`() {
        assertEquals(
            emptyList<Core>(),
            Core.entries.filter {
                it !in setOf(Core.DOLPHIN, Core.FLYCAST, Core.ARMSX2, Core.PCEE2) &&
                    hasLargeStates(it)
            },
        )
    }

    @Test
    fun `a device that reports OpenGL ES 3_0 gets ES 3`() {
        assertEquals(SessionConfig.GlesVersion.GLES_3, glesVersionOf(0x30000))
    }

    @Test
    fun `a device that reports OpenGL ES 3_2 gets ES 3`() {
        assertEquals(SessionConfig.GlesVersion.GLES_3, glesVersionOf(0x30002))
    }

    @Test
    fun `a device that reports OpenGL ES 2_0 gets ES 2`() {
        assertEquals(SessionConfig.GlesVersion.GLES_2, glesVersionOf(0x20000))
    }

    @Test
    fun `OpenGL ES 3_2 is reported from 3_2 on`() {
        assertEquals(true, doesGles32(0x30002))
        assertEquals(true, doesGles32(0x40000))
        assertEquals(false, doesGles32(0x30001))
        assertEquals(false, doesGles32(0x20000))
    }

    private val ports =
        arrayOf(
            arrayOf(Controller(1, "Gamepad"), Controller(2, null), Controller(3, "Mouse")),
            arrayOf(Controller(5, "Pad 2")),
        )

    @Test
    fun `a port offers its controllers with their description`() {
        assertEquals(listOf(1 to "Gamepad", 3 to "Mouse"), controllersOf(ports, 0))
        assertEquals(listOf(5 to "Pad 2"), controllersOf(ports, 1))
    }

    @Test
    fun `a port the core does not have offers no controller`() {
        assertEquals(emptyList<Pair<Int, String>>(), controllersOf(ports, 2))
        assertEquals(emptyList<Pair<Int, String>>(), controllersOf(ports, -1))
    }

    @Test
    fun `the engine runs only while the screen is resumed and the game running`() {
        assertTrue(shouldRun(resumed = true, running = true))
        assertFalse(shouldRun(resumed = false, running = true))
        assertFalse(shouldRun(resumed = true, running = false))
    }

    @Test
    fun `a call on a closed session is not made and answers null`() =
        runBlocking {
            var called = false
            val answer = answerOrNull(true, { fail("no failure expected") }) { called = true }
            assertNull(answer)
            assertFalse(called)
        }

    @Test
    fun `a call that answers gives its answer`() =
        runBlocking {
            assertEquals(4, answerOrNull(false, { fail("no failure expected") }) { 4 })
        }

    @Test
    fun `a call that fails answers null and reports the failure`() =
        runBlocking {
            val failures = mutableListOf<Exception>()
            val error = IllegalStateException("engine gone")
            val answer = answerOrNull<Int>(false, { failures.add(it) }) { throw error }
            assertNull(answer)
            assertEquals(listOf("engine gone"), failures.map { it.message })
        }

    @Test
    fun `a cancelled call stays cancelled`() {
        val failures = mutableListOf<Exception>()
        try {
            runBlocking { answerOrNull<Int>(false, { failures.add(it) }) { throw CancellationException("stop") } }
            fail("the cancellation must propagate")
        } catch (expected: CancellationException) {
            assertTrue(failures.isEmpty())
        }
    }

    @Test
    fun `a call that never answers gives null and reports the failure after the timeout`() =
        runBlocking {
            val failures = mutableListOf<Exception>()
            val answer = answerOrNull<Int>(false, { failures.add(it) }, timeoutMillis = 20) { awaitCancellation() }
            assertNull(answer)
            assertEquals(1, failures.size)
        }

    @Test
    fun `the engine is told to start when it has not been told anything yet`() {
        assertEquals(true, engineChange(null, true))
        assertEquals(false, engineChange(null, false))
    }

    @Test
    fun `the engine is told nothing when it already is as wanted`() {
        assertNull(engineChange(true, true))
        assertNull(engineChange(false, false))
    }

    @Test
    fun `the engine is told to change when the want changes`() {
        assertEquals(false, engineChange(true, false))
        assertEquals(true, engineChange(false, true))
    }

    @Test
    fun `only the Vulkan error of the engine is a Vulkan failure`() {
        assertTrue(isVulkanFailure(RetroException(errorCode = 5)))
        assertFalse(isVulkanFailure(RetroException(errorCode = -1)))
        assertFalse(isVulkanFailure(IllegalStateException("another failure")))
    }
}
