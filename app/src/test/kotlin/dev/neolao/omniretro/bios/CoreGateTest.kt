package dev.neolao.omniretro.bios

import dev.neolao.omniretro.rom.AssetsFailure
import dev.neolao.omniretro.rom.Core
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

class CoreGateTest {
    private val ppssppAssets =
        CORE_REQUIREMENTS
            .getValue(
                Core.PPSSPP,
            ).filterIsInstance<CoreRequirement.BundledAssets>()
            .single()

    @Test
    fun `a core with no requirement goes`() {
        assertEquals(
            CoreGate.Go,
            checkCore(Core.MGBA, is64Bit = true, gles3 = false, vulkan = true) {
                error("no assets expected")
            },
        )
    }

    @Test
    fun `mupen64plus goes with GLES 3 and asks for no assets`() {
        assertEquals(
            CoreGate.Go,
            checkCore(Core.MUPEN64PLUS_NEXT, is64Bit = true, gles3 = true, vulkan = true) {
                error("no assets expected")
            },
        )
    }

    @Test
    fun `dolphin stops without GLES 3, then prepares its assets and goes`() {
        assertEquals(
            CoreGate.NeedsGles3,
            checkCore(Core.DOLPHIN, is64Bit = true, gles3 = false, vulkan = true) {
                error("no extraction expected")
            },
        )
        val asked = mutableListOf<CoreRequirement.BundledAssets>()
        assertEquals(
            CoreGate.Go,
            checkCore(Core.DOLPHIN, is64Bit = true, gles3 = true, vulkan = true) {
                asked.add(it).let { null }
            },
        )
        assertEquals(listOf(CoreRequirement.BundledAssets("dolphin.zip", "dolphin-emu", "2612", 3_401_072L)), asked)
    }

    @Test
    fun `dolphin stops in a 32-bit process before anything else, whatever the phone does`() {
        for (gles3 in listOf(false, true)) {
            val gate =
                checkCore(
                    Core.DOLPHIN,
                    is64Bit = false,
                    gles3 = gles3,
                    vulkan = true,
                ) { error("no extraction expected") }
            assertEquals(CoreGate.Needs64Bit, gate)
        }
    }

    @Test
    fun `the cores that have a 32-bit library go in a 32-bit process`() {
        assertEquals(
            CoreGate.Go,
            checkCore(Core.MGBA, is64Bit = false, gles3 = false, vulkan = true) {
                error("no assets expected")
            },
        )
        val gate =
            checkCore(
                Core.MUPEN64PLUS_NEXT,
                is64Bit = false,
                gles3 = true,
                vulkan = true,
            ) { error("no assets expected") }
        assertEquals(CoreGate.Go, gate)
    }

    @Test
    fun `dolphin unpacked size and folder match the bundled archive`() {
        val assets = CORE_REQUIREMENTS.getValue(Core.DOLPHIN).filterIsInstance<CoreRequirement.BundledAssets>().single()
        ZipFile(File("src/main/assets/${assets.archive}")).use { zip ->
            val entries = zip.entries().toList()
            assertEquals(assets.unpackedBytes, entries.sumOf { it.size })
            assertTrue(entries.all { it.name.startsWith("${assets.folder}/") })
        }
    }

    private fun assetsOf(core: Core) =
        CORE_REQUIREMENTS.getValue(core).filterIsInstance<CoreRequirement.BundledAssets>().single()

    @Test
    fun `a Dreamcast game only needs a 64-bit process`() {
        assertEquals(
            CoreGate.Needs64Bit,
            checkCore(Core.FLYCAST, is64Bit = false, gles3 = true, vulkan = true) { null },
        )
        assertEquals(CoreGate.Go, checkCore(Core.FLYCAST, is64Bit = true, gles3 = false, vulkan = false) { null })
    }

    private val ps2Cores = listOf(Core.ARMSX2, Core.PCEE2)

    @Test
    fun `a PlayStation 2 core stops in a 32-bit process, then without Vulkan, before any extraction`() {
        for (core in ps2Cores) {
            for (vulkan in listOf(false, true)) {
                val gate =
                    checkCore(core, is64Bit = false, gles3 = true, vulkan = vulkan) { error("no extraction expected") }
                assertEquals(core.id, CoreGate.Needs64Bit, gate)
            }
            val without =
                checkCore(core, is64Bit = true, gles3 = true, vulkan = false) { error("no extraction expected") }
            assertEquals(core.id, CoreGate.NeedsVulkan, without)
        }
    }

    @Test
    fun `a PlayStation 2 core asks no OpenGL ES 3, prepares its assets and goes`() {
        for (core in ps2Cores) {
            val asked = mutableListOf<CoreRequirement.BundledAssets>()

            val gate = checkCore(core, is64Bit = true, gles3 = false, vulkan = true) { asked.add(it).let { null } }

            assertEquals(core.id, CoreGate.Go, gate)
            assertEquals(core.id, listOf(assetsOf(core)), asked)
        }
    }

    @Test
    fun `the cores without a Vulkan requirement go on a device without Vulkan`() {
        assertEquals(
            CoreGate.Go,
            checkCore(Core.MGBA, is64Bit = true, gles3 = false, vulkan = false) {
                error("no assets expected")
            },
        )
        val dolphin = checkCore(Core.DOLPHIN, is64Bit = true, gles3 = true, vulkan = false) { null }
        assertEquals(CoreGate.Go, dolphin)
    }

    @Test
    fun `the bundled archives of the PlayStation 2 cores match their size, folder and version`() {
        for (core in ps2Cores) {
            val assets = assetsOf(core)
            val file = File("src/main/assets/${assets.archive}")
            ZipFile(file).use { zip ->
                val entries = zip.entries().toList()
                assertEquals(core.id, assets.unpackedBytes, entries.sumOf { it.size })
                assertTrue(core.id, entries.filter { !it.isDirectory }.all { it.name.startsWith("${assets.folder}/") })
            }
            val hex =
                MessageDigest
                    .getInstance(
                        "SHA-256",
                    ).digest(file.readBytes())
                    .joinToString("") { "%02x".format(it) }
            assertTrue(core.id, hex.startsWith(assets.version))
        }
    }

    @Test
    fun `the assets of a PlayStation 2 core are unpacked in the system folder of that core`() {
        val files = File("files")
        for (core in ps2Cores) {
            val unpacked = File(systemDirectory(files, core), assetsOf(core).folder)

            assertTrue(core.id, unpacked.path.startsWith(systemDirectory(files, core).path + File.separator))
        }
    }

    @Test
    fun `Vulkan 1_1 needs Android 8 and the hardware feature of that version`() {
        val asked = mutableListOf<Int>()

        assertEquals(false, doesVulkan11(25) { asked.add(it).let { true } })
        assertEquals(emptyList<Int>(), asked)
        assertEquals(false, doesVulkan11(26) { false })
        assertEquals(true, doesVulkan11(26) { asked.add(it).let { true } })
        assertEquals(true, doesVulkan11(35) { true })
        assertEquals(listOf(0x401000), asked)
    }

    @Test
    fun `both GLES 3 cores stop without GLES 3 before any extraction`() {
        for (core in listOf(Core.MUPEN64PLUS_NEXT, Core.PPSSPP)) {
            assertEquals(
                CoreGate.NeedsGles3,
                checkCore(core, is64Bit = true, gles3 = false, vulkan = true) { error("no extraction expected") },
            )
        }
    }

    @Test
    fun `ppsspp prepares its assets then goes`() {
        val asked = mutableListOf<CoreRequirement.BundledAssets>()
        val gate = checkCore(Core.PPSSPP, is64Bit = true, gles3 = true, vulkan = true) { asked.add(it).let { null } }
        assertEquals(CoreGate.Go, gate)
        assertEquals(listOf(ppssppAssets), asked)
    }

    @Test
    fun `ppsspp stops with the failure of its assets`() {
        val gate = checkCore(Core.PPSSPP, is64Bit = true, gles3 = true, vulkan = true) { AssetsFailure.NoSpace }
        assertEquals(CoreGate.AssetsFailed(AssetsFailure.NoSpace), gate)
    }

    @Test
    fun `ppsspp unpacked size matches the bundled archive`() {
        val archive = File("src/main/assets/${ppssppAssets.archive}")
        ZipFile(archive).use { zip ->
            val entries = zip.entries().toList()
            assertEquals(17_125_388L, entries.sumOf { it.size })
            assertTrue(entries.all { it.name.startsWith("${ppssppAssets.folder}/") })
        }
        assertEquals(17_125_388L, ppssppAssets.unpackedBytes)
    }

    @Test
    fun `ppsspp version is the SHA-256 prefix of the bundled archive`() {
        val bytes = File("src/main/assets/${ppssppAssets.archive}").readBytes()
        val hex = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        assertTrue(hex.startsWith(ppssppAssets.version))
    }
}
