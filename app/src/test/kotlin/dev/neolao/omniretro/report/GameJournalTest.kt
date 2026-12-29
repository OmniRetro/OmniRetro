package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GameJournalTest {
    private fun file(vararg lines: String) = launchHeader("L1") + lines.joinToString("") { it }

    @Test
    fun `reads the events in order`() {
        val text = file(journalLine(0, "Game loaded"), journalLine(2500, "First image"))
        assertEquals(
            listOf(JournalEvent(0, "Game loaded"), JournalEvent(2500, "First image")),
            parseJournal(text, "L1"),
        )
    }

    @Test
    fun `keeps the last events only`() {
        val text = file(*Array(100) { journalLine(it * 1000L, "event $it") })
        val events = parseJournal(text, "L1")!!
        assertEquals(JOURNAL_KEPT_EVENTS, events.size)
        assertEquals("event 99", events.last().text)
        assertEquals("event ${100 - JOURNAL_KEPT_EVENTS}", events.first().text)
    }

    @Test
    fun `ignores the journal of another launch`() {
        assertNull(parseJournal(file(journalLine(0, "x")), "L2"))
    }

    @Test
    fun `ignores a last line that was cut and a malformed line`() {
        val text = file(journalLine(0, "ok"), "garbage\n", journalLine(5, "cut").dropLast(3))
        assertEquals(listOf(JournalEvent(0, "ok")), parseJournal(text, "L1"))
    }

    @Test
    fun `keeps an event on one line without folder or tab`() {
        val line = journalLine(10, "Option\tx\nin /storage/emulated/0/Roms/a.gba")
        val event = parseJournal(file(line), "L1")!!.single()
        assertEquals("Option x in <folder>/a.gba", event.text)
    }

    @Test
    fun `reads an empty file and a header alone as no event`() {
        assertNull(parseJournal("", "L1"))
        assertEquals(emptyList<JournalEvent>(), parseJournal(launchHeader("L1"), "L1"))
    }

    @Test
    fun `appends each line until the file is long and then rewrites it with the last events`() {
        val writer = JournalWriter("L1")
        val steps = (1..JOURNAL_COMPACTION_LINES + 1).map { writer.add(journalLine(it * 1000L, "event $it")) }
        assertEquals(true, steps.take(JOURNAL_COMPACTION_LINES).all { it is JournalStep.Append })
        val rewrite = steps.last() as JournalStep.Rewrite
        val events = parseJournal(rewrite.text, "L1")!!
        assertEquals(JOURNAL_KEPT_EVENTS, events.size)
        assertEquals("event ${JOURNAL_COMPACTION_LINES + 1}", events.last().text)
    }

    @Test
    fun `appends again after a rewrite`() {
        val writer = JournalWriter("L1")
        repeat(JOURNAL_COMPACTION_LINES + 1) { writer.add(journalLine(it.toLong(), "event $it")) }
        assertEquals(true, writer.add(journalLine(0, "next")) is JournalStep.Append)
    }
}
