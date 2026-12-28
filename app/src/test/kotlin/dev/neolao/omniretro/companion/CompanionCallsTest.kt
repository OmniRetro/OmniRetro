package dev.neolao.omniretro.companion

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class CompanionCallsTest {
    private val console = COMPANION_CONSOLES.getValue("snes")
    private val companion = (readCompanion(companionZip().inputStream(), console) as CompanionReading.Ready).companion

    private fun parse(text: String): CompanionCall = companionCallOf(text, console, companion.changes)

    private fun assertRefused(
        code: RefusalCode,
        id: Int,
        text: String,
    ) {
        val call = parse(text)
        assertEquals("$text gave $call", code, (call as? CompanionCall.Refused)?.code)
        assertEquals(id, (call as CompanionCall.Refused).id)
    }

    @Test
    fun `reads a watch and keeps its rate between 1 and 60`() {
        fun watch(rate: String) =
            parse("""{ "call": "watch", "id": 3, "watch": 2, "ranges": [[8257536, 2]], "rate": $rate }""")

        assertEquals(CompanionCall.Watch(3, 2, listOf(MemoryPlace(0x7E0000, 2)), 10), watch("10"))
        assertEquals(60, (watch("1000") as CompanionCall.Watch).rate)
        assertEquals(1, (watch("0") as CompanionCall.Watch).rate)
    }

    @Test
    fun `reads the end of a watch, a read and a part of the game file`() {
        assertEquals(CompanionCall.Unwatch(2), parse("""{ "call": "unwatch", "watch": 2 }"""))
        assertEquals(
            CompanionCall.Read(4, listOf(MemoryPlace(0x7E0000, 0x20000))),
            parse("""{ "call": "read", "id": 4, "ranges": [[8257536, 131072]] }"""),
        )
        assertEquals(CompanionCall.Rom(5, 16, 1024), parse("""{ "call": "rom", "id": 5, "start": 16, "size": 1024 }"""))
    }

    @Test
    fun `reads a change with the bytes of each value`() {
        val call = parse("""{ "call": "change", "id": 6, "name": "rich", "writes": [[8319840, "5wM="]] }""")

        val change = call as CompanionCall.Change
        assertEquals(6, change.id)
        assertEquals(true, change.isCheat)
        assertArrayEquals(intArrayOf(0xF360, 0xF361), change.offsets)
        assertArrayEquals(byteArrayOf(0xE7.toByte(), 3), change.bytes)
    }

    @Test
    fun `refuses a change that the companion does not declare`() {
        fun change(
            name: String,
            address: Int,
            data: String,
        ) = """{ "call": "change", "id": 7, "name": "$name", "writes": [[$address, "$data"]] }"""

        assertRefused(RefusalCode.NOT_DECLARED, 7, change("unknown", 0x7E0202, "AQ=="))
        assertRefused(RefusalCode.NOT_DECLARED, 7, change("choose", 0x7E0010, "AQ=="))
        assertRefused(RefusalCode.NOT_DECLARED, 7, change("choose", 0x7E0202, "AQE="))
        assertRefused(RefusalCode.NOT_DECLARED, 7, change("choose", 0x7EF360, "AQE="))
    }

    @Test
    fun `refuses the whole change when one of its writes is not declared`() {
        val writes = """[[8258050, "AQ=="], [8257552, "AQ=="]]"""

        assertRefused(
            RefusalCode.NOT_DECLARED,
            8,
            """{ "call": "change", "id": 8, "name": "choose", "writes": $writes }""",
        )
    }

    @Test
    fun `refuses memory outside the console`() {
        for (range in listOf(
            "[8257535, 1]",
            "[8388607, 2]",
            "[8257536, 0]",
            "[8257536, -1]",
            "[8257536, 2147483647]",
        )) {
            assertRefused(RefusalCode.INVALID, 9, """{ "call": "read", "id": 9, "ranges": [$range] }""")
        }
    }

    @Test
    fun `refuses more memory in one call than the console has`() {
        val twice = """{ "call": "read", "id": 1, "ranges": [[8257536, 131072], [8257536, 1]] }"""

        assertRefused(RefusalCode.INVALID, 1, twice)
    }

    @Test
    fun `refuses more than 1 MB of the game file or a place before it`() {
        assertRefused(RefusalCode.INVALID, 1, """{ "call": "rom", "id": 1, "start": 0, "size": 1048577 }""")
        assertRefused(RefusalCode.INVALID, 1, """{ "call": "rom", "id": 1, "start": -1, "size": 1 }""")
        assertRefused(RefusalCode.INVALID, 1, """{ "call": "rom", "id": 1, "start": 0, "size": -1 }""")
    }

    @Test
    fun `refuses what it does not understand`() {
        assertRefused(RefusalCode.INVALID, 0, "nonsense")
        assertRefused(RefusalCode.INVALID, 2, """{ "call": "dance", "id": 2 }""")
        assertRefused(RefusalCode.INVALID, 2, """{ "call": "read", "id": 2 }""")
        assertRefused(
            RefusalCode.INVALID,
            2,
            """{ "call": "change", "id": 2, "name": "choose", "writes": [[8258050, "%"]] }""",
        )
    }

    @Test
    fun `refuses an address so far that adding to it starts again from the lowest`() {
        assertRefused(RefusalCode.INVALID, 8, """{ "call": "read", "id": 8, "ranges": [[9223372036854775807, 1]] }""")
        assertRefused(RefusalCode.INVALID, 8, """{ "call": "rom", "id": 8, "start": 9223372036854775807, "size": 1 }""")
    }

    @Test
    fun `a change is written only in a running game, and a cheat only when the player allows it`() {
        val cheat = CompanionCall.Change(1, isCheat = true, IntArray(0), ByteArray(0))
        val change = CompanionCall.Change(1, isCheat = false, IntArray(0), ByteArray(0))

        assertEquals(null, refusalOf(change, isRunning = true, cheatsAllowed = false))
        assertEquals(null, refusalOf(cheat, isRunning = true, cheatsAllowed = true))
        assertEquals(RefusalCode.CHEATS_OFF, refusalOf(cheat, isRunning = true, cheatsAllowed = false))
        assertEquals(RefusalCode.PAUSED, refusalOf(change, isRunning = false, cheatsAllowed = true))
        assertEquals(RefusalCode.PAUSED, refusalOf(cheat, isRunning = false, cheatsAllowed = false))
    }
}
