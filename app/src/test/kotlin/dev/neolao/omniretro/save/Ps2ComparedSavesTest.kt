package dev.neolao.omniretro.save

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Test

private const val FF12 = "BESLES-54355-00"
private const val OKAMI = "BESLES-54439OKAMI"

class Ps2ComparedSavesTest {
    @Test
    fun `compares only the saves of the game on the shared card`() {
        val before = compared(ps2TestCard(TestSave(FF12, 1)))

        assertArrayEquals(before, compared(ps2TestCard(TestSave(OKAMI, 5), TestSave(FF12, 1))))
        assertFalse(before.contentEquals(compared(ps2TestCard(TestSave(FF12, 2)))))
    }

    @Test
    fun `compares the whole shared card when the game has no save of its serial, and a card per game always`() {
        val archive = archiveOf(ps2TestCard(TestSave(OKAMI)))

        assertArrayEquals(archive, comparedSaves(archive, Ps2SharedCard, "SLES-54355"))
        assertArrayEquals(archive, comparedSaves(archive, Ps2GameCard("Okami"), "SLES-54439"))
        assertArrayEquals(ByteArray(0), comparedSaves(ByteArray(0), Ps2SharedCard, "SLES-54355"))
    }

    @Test
    fun `compares the whole archive when the shared card is damaged or missing from it`() {
        val damaged = archiveOf(ps2TestCard(TestSave(FF12)).also { it[42 * 1056 + 80] = 99 })
        val other = packSaveData(mapOf("Other.ps2" to mapOf("Other.ps2" to ByteArray(3))))

        assertArrayEquals(damaged, comparedSaves(damaged, Ps2SharedCard, "SLES-54355"))
        assertArrayEquals(other, comparedSaves(other, Ps2SharedCard, "SLES-54355"))
    }

    private fun archiveOf(card: ByteArray): ByteArray = packSaveData(mapOf("Mcd001.ps2" to mapOf("Mcd001.ps2" to card)))

    private fun compared(card: ByteArray): ByteArray = comparedSaves(archiveOf(card), Ps2SharedCard, "SLES-54355")
}
