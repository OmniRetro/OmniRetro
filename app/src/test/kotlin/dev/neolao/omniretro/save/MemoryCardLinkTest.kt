package dev.neolao.omniretro.save

import dev.neolao.omniretro.rom.Core
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.nio.file.Files

/** Real links, as the phone makes them. */
private object RealLinks : FileLinks {
    override fun isLink(file: File): Boolean = Files.isSymbolicLink(file.toPath())

    override fun link(
        target: File,
        link: File,
    ) {
        Files.createSymbolicLink(link.toPath(), target.toPath())
    }
}

class MemoryCardLinkTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val system get() = File(tmp.root, "files/system/armsx2")
    private val coreSaves get() = File(tmp.root, "files/core-saves")
    private val card get() = File(coreSaves, "ps2/Game.ps2")

    @Test
    fun `ARMSX2 opens the card in its system folder and PCEE2 in the saves folder it is given`() {
        assertEquals(File(system, "pcsx2/memcards/Mcd001.ps2"), memoryCardPathOf(Core.ARMSX2, system, coreSaves))
        assertEquals(File(coreSaves, "pcsx2/memcards/Mcd001.ps2"), memoryCardPathOf(Core.PCEE2, system, coreSaves))
    }

    @Test
    fun `Flycast opens the first card of its system folder`() {
        assertEquals(File(system, "dc/vmu_save_A1.bin"), memoryCardPathOf(Core.FLYCAST, system, coreSaves))
    }

    @Test
    fun `a core that has no such card has no place for it`() {
        assertEquals(null, memoryCardPathOf(Core.DOLPHIN, system, coreSaves))
    }

    private val link get() = checkNotNull(memoryCardPathOf(Core.ARMSX2, system, coreSaves))

    @Test
    fun `links the place the core opens to the card of the game, creating its folder`() {
        card.parentFile.mkdirs()
        card.writeBytes(byteArrayOf(1, 2, 3))

        val result = linkMemoryCard(card, link, RealLinks)

        assertEquals(MemoryCardLink.Linked, result)
        assertTrue(RealLinks.isLink(link))
        assertArrayEquals(byteArrayOf(1, 2, 3), link.readBytes())
    }

    @Test
    fun `the link of a game without a card is dangling and the core creates the card through it`() {
        card.parentFile.mkdirs()

        assertEquals(MemoryCardLink.Linked, linkMemoryCard(card, link, RealLinks))
        assertFalse(card.exists())
        link.writeBytes(byteArrayOf(9, 9))

        assertArrayEquals(byteArrayOf(9, 9), card.readBytes())
    }

    @Test
    fun `replaces the link of another game and never leaves it`() {
        val other = File(coreSaves, "ps2/Other.ps2")
        other.parentFile.mkdirs()
        other.writeBytes(byteArrayOf(4))
        card.writeBytes(byteArrayOf(5))
        linkMemoryCard(other, link, RealLinks)

        linkMemoryCard(card, link, RealLinks)

        assertArrayEquals(byteArrayOf(5), link.readBytes())
        assertArrayEquals(byteArrayOf(4), other.readBytes())
    }

    @Test
    fun `moves a real file found there aside instead of deleting it`() {
        link.parentFile.mkdirs()
        link.writeBytes(byteArrayOf(7, 7))
        card.parentFile.mkdirs()

        assertEquals(MemoryCardLink.Linked, linkMemoryCard(card, link, RealLinks))

        assertTrue(RealLinks.isLink(link))
        val aside = link.parentFile.listFiles()!!.filter { it.name != link.name }
        assertEquals(1, aside.size)
        assertArrayEquals(byteArrayOf(7, 7), aside.single().readBytes())
    }

    @Test
    fun `keeps each real file it moves aside`() {
        card.parentFile.mkdirs()
        for (tag in 1..2) {
            link.parentFile.mkdirs()
            link.delete()
            link.writeBytes(byteArrayOf(tag.toByte()))
            linkMemoryCard(card, link, RealLinks)
        }

        val aside = link.parentFile.listFiles()!!.filter { it.name != link.name }

        assertEquals(setOf(1.toByte(), 2.toByte()), aside.map { it.readBytes().single() }.toSet())
    }

    @Test
    fun `leaves no link when the link cannot be made`() {
        val other = File(coreSaves, "ps2/Other.ps2")
        other.parentFile.mkdirs()
        linkMemoryCard(other, link, RealLinks)
        val failing =
            object : FileLinks by RealLinks {
                override fun link(
                    target: File,
                    link: File,
                ): Unit = throw IOException("no symlink here")
            }

        val result = linkMemoryCard(card, link, failing)

        assertTrue(result is MemoryCardLink.Failed)
        assertFalse(RealLinks.isLink(link))
    }

    @Test
    fun `fails when the folder of the link cannot be made`() {
        system.parentFile.mkdirs()
        system.writeBytes(byteArrayOf(1))

        assertTrue(linkMemoryCard(card, link, RealLinks) is MemoryCardLink.Failed)
    }
}
