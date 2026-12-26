package dev.neolao.omniretro.sync

import dev.neolao.omniretro.folder.FileFolder
import dev.neolao.omniretro.save.SaveLock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LocalSavesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `lists the saves of a system and not the memory card folders its emulator keeps`() =
        runBlocking {
            val system = File(tmp.root, "gamecube").apply { mkdirs() }
            File(system, "Luigi.slot1.omstate").writeBytes(byteArrayOf(1))
            File(system, "GC/USA/Card A").mkdirs()
            File(system, "GC/USA/Card A/01-GLME-save.gci").writeBytes(byteArrayOf(2))
            val psp = File(tmp.root, "psp/PSP/SAVEDATA/ULUS10041").apply { mkdirs() }
            File(psp, "DATA.BIN").writeBytes(byteArrayOf(3))
            val saves =
                LocalSaves(FileFolder(tmp.root), listOf("gamecube", "psp"), SaveLock()) { FileFolder(tmp.newFolder()) }

            assertEquals(listOf(SavePath("gamecube", "Luigi.slot1.omstate")), saves.paths(null))
        }
}
