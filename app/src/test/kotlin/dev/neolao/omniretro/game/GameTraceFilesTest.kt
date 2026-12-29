package dev.neolao.omniretro.game

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GameTraceFilesTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun `reads the older half of the engine log first`() {
        val files = gameTraceFiles(temp.root)
        files.olderEngineLog.writeText("first\nsecond\n")
        files.engineLog.writeText("third\n")

        assertEquals(listOf("first", "second", "third"), files.engineLogLines())
    }

    @Test
    fun `reads the engine log while it has no older half`() {
        val files = gameTraceFiles(temp.root)
        files.engineLog.writeText("only\n")

        assertEquals(listOf("only"), files.engineLogLines())
    }

    @Test
    fun `gives no line without a diagnostic`() {
        assertEquals(emptyList<String>(), gameTraceFiles(temp.root).engineLogLines())
    }
}
