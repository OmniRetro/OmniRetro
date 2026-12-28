package dev.neolao.omniretro.companion

import org.junit.Assert.assertArrayEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GameContentTest {
    @get:Rule
    val folder = TemporaryFolder()
    private lateinit var file: File

    @Before
    fun writeGame() {
        file = folder.newFile("game.sfc")
        file.writeBytes(byteArrayOf(0, 1, 2, 3, 4))
    }

    @Test
    fun `reads a part of the game file`() {
        assertArrayEquals(byteArrayOf(1, 2, 3), gameContentOf(file, "snes", 1, 3))
    }

    @Test
    fun `reads what is left at the end of the game file and nothing after it`() {
        assertArrayEquals(byteArrayOf(3, 4), gameContentOf(file, "snes", 3, 100))
        assertArrayEquals(ByteArray(0), gameContentOf(file, "snes", 5, 1))
        assertArrayEquals(ByteArray(0), gameContentOf(file, "snes", 5_000_000_000, 1))
    }

    @Test
    fun `leaves out the copier header of a Super Nintendo game`() {
        val content = ByteArray(1024) { 7 }
        file.writeBytes(ByteArray(512) + content)

        assertArrayEquals(content, gameContentOf(file, "snes", 0, 4096))
        assertArrayEquals(ByteArray(512) + content, gameContentOf(file, "md", 0, 4096))
    }
}
