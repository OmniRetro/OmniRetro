package dev.neolao.omniretro.rom

import dev.neolao.omniretro.game.REWIND_SNAPSHOT_BYTES
import dev.neolao.omniretro.game.rewinds
import dev.neolao.omniretro.touch.padOf
import dev.neolao.omniretro.ui.SYSTEM_NAMES
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every table keyed by system must have a row for each known system (ADR 020). */
class KnownSystemsTest {
    // The tests run in the app module directory.
    private val appDir = File("src")

    private val allAbis = listOf("arm64-v8a", "x86_64", "armeabi-v7a")

    /** The cores that are not vendored for every ABI; a system's other cores are, and the app offers only the packaged ones. */
    private val abisOfCoresWithFewer =
        mapOf(
            Core.DOLPHIN to listOf("arm64-v8a", "x86_64"),
            Core.FLYCAST to listOf("arm64-v8a", "x86_64"),
            Core.ARMSX2 to listOf("arm64-v8a"),
            Core.PCEE2 to listOf("arm64-v8a", "x86_64"),
            Core.AZAHAR to listOf("arm64-v8a"),
        )

    private fun abisOf(core: Core): List<String> = abisOfCoresWithFewer[core] ?: allAbis

    @Test
    fun `every known system has a display name`() {
        for (system in KNOWN_SYSTEMS) {
            assertTrue("no display name for $system", system in SYSTEM_NAMES)
        }
    }

    @Test
    fun `every known system has a game database asset`() {
        for (system in KNOWN_SYSTEMS) {
            val file = File(appDir, "main/assets/gamedb/$system.tsv")
            assertTrue("no game database for $system", file.isFile)
        }
    }

    @Test
    fun `every known system has a touch pad`() {
        for (system in KNOWN_SYSTEMS) {
            assertNotNull("no touch pad for $system", padOf(system))
        }
    }

    @Test
    fun `every known system that rewinds has a rewind snapshot estimate`() {
        for (system in KNOWN_SYSTEMS.filter { rewinds(it) }) {
            assertTrue("no rewind estimate for $system", (REWIND_SNAPSHOT_BYTES[system] ?: 0) > 0)
        }
    }

    @Test
    fun `every known system has each of its cores in every abi the table lists for it`() {
        for (system in KNOWN_SYSTEMS) {
            for (core in coresOf(system)) {
                for (abi in abisOf(core)) {
                    val file = File(appDir, "main/jniLibs/$abi/${core.libraryFileName}")
                    assertTrue("no ${core.libraryFileName} in $abi for $system", file.isFile)
                }
            }
        }
    }

    @Test
    fun `a core the table says lacks an abi really lacks it`() {
        for ((core, abis) in abisOfCoresWithFewer) {
            for (abi in allAbis - abis.toSet()) {
                val file = File(appDir, "main/jniLibs/$abi/${core.libraryFileName}")
                assertTrue("${core.libraryFileName} is in $abi: list the abi", !file.exists())
            }
        }
    }
}
