package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.Entry
import dev.neolao.omniretro.folder.FileFolder
import dev.neolao.omniretro.folder.Folder
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.lang.ref.WeakReference

private const val SAVES = 8

/** A folder that remembers the bytes it gave, to tell how many of them are still held when it gives more. */
private class WatchedFolder(
    private val inner: Folder,
    private val given: MutableList<WeakReference<ByteArray>>,
    private val mostHeld: MutableList<Int>,
) : Folder by inner {
    override fun folders(): Map<String, Folder> = inner.folders().mapValues { WatchedFolder(it.value, given, mostHeld) }

    override fun subfolder(
        name: String,
        create: Boolean,
    ): Folder? = inner.subfolder(name, create)?.let { WatchedFolder(it, given, mostHeld) }

    override fun read(entry: Entry): ByteArray {
        System.gc()
        mostHeld.add(given.count { it.get() != null })
        val bytes = inner.read(entry)
        given.add(WeakReference(bytes))
        return bytes
    }
}

class SaveDataMemoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val given = mutableListOf<WeakReference<ByteArray>>()
    private val mostHeld = mutableListOf<Int>()

    private fun saveBytes(index: Int) = ByteArray(200_000) { (index + it).toByte() }

    private fun fill(root: File) {
        for (index in 0 until SAVES) {
            val folder = File(root, "PSP/SAVEDATA/SAVE$index")
            folder.mkdirs()
            File(folder, "DATA.BIN").writeBytes(saveBytes(index))
        }
    }

    private fun watched(dir: File): Folder = WatchedFolder(FileFolder(dir), given, mostHeld)

    private fun appOf(core: File) =
        AppSaveData(saveDataFolder(watched(core)), FileFolder(core), PspSaveData) { "folder" }

    @Test
    fun `a start reads the saves of the app and of the folder one at a time`() {
        val core = tmp.newFolder("core")
        val folder = tmp.newFolder("psp")
        fill(core)
        fill(folder)
        syncSaveData("Game", appOf(core), watched(folder), FileFolder(tmp.newFolder()), FileFolder(tmp.newFolder()), 1L)
        assertTrue("most bytes held at a read: ${mostHeld.max()}", mostHeld.max() <= 2)
    }

    @Test
    fun `a leave without any change reads the saves of the app one at a time`() {
        val core = tmp.newFolder("core")
        val folder = tmp.newFolder("psp")
        fill(core)
        fill(folder)
        val app = appOf(core)
        syncSaveData("Game", app, FileFolder(folder), FileFolder(tmp.newFolder()), FileFolder(tmp.newFolder()), 1L)
        mostHeld.clear()
        val session =
            SaveDataSession(
                "Game",
                app,
                FileFolder(folder),
                FileFolder(tmp.newFolder()),
                FileFolder(tmp.newFolder()),
                1L,
            )
        session.packSaves()
        assertTrue("saves read: ${mostHeld.size}", mostHeld.size >= SAVES)
        assertTrue("most bytes held at a read: ${mostHeld.max()}", mostHeld.max() <= 2)
    }
}
