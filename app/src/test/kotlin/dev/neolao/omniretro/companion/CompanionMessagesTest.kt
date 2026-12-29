package dev.neolao.omniretro.companion

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class CompanionMessagesTest {
    private fun assertMessage(
        expected: String,
        actual: String,
    ) = assertEquals(JSONObject(expected).toString(), JSONObject(actual).toString())

    @Test
    fun `greets the page with its description and what runs`() {
        val console = COMPANION_CONSOLES.getValue("md")
        val manifest = CompanionManifest.of(JSONObject("""{ "api": 1, "games": [] }"""))

        assertMessage(
            """{ "api": 1, "manifest": { "api": 1, "games": [] }, "console": "megadrive", "crc": "0012ABCD",
              "byteOrder": "big", "areas": [{ "name": "work RAM", "at": 16711680, "size": 65536 }],
              "host": "OmniRetro" }""",
            CompanionMessages.hello(manifest, console, 0x12ABCD),
        )
    }

    @Test
    fun `names each area of the memory of the console`() {
        val manifest = CompanionManifest.of(JSONObject("""{ "api": 1, "games": [] }"""))

        val hello = JSONObject(CompanionMessages.hello(manifest, COMPANION_CONSOLES.getValue("gbc"), 1))

        assertEquals("gameboycolor", hello.getString("console"))
        assertMessage(
            """{ "areas": [{ "name": "work RAM, banks 0 and 1", "at": 49152, "size": 8192 },
              { "name": "work RAM, banks 2 to 7", "at": 65536, "size": 24576 }] }""",
            JSONObject().put("areas", hello.getJSONArray("areas")).toString(),
        )
    }

    @Test
    fun `gives bytes as base64 text`() {
        assertMessage("""{ "answer": 3, "data": "5wM=" }""", CompanionMessages.answer(3, byteArrayOf(0xE7.toByte(), 3)))
        assertMessage("""{ "answer": 3, "data": "" }""", CompanionMessages.answer(3))
        assertMessage(
            """{ "watch": 2, "frame": 60, "data": "AQ==" }""",
            CompanionMessages.watched(WatchedBytes(2, byteArrayOf(1)), 60),
        )
    }

    @Test
    fun `tells why a call is refused and when the game stops`() {
        assertMessage(
            """{ "answer": 4, "error": { "code": "cheats-off", "message": "no" } }""",
            CompanionMessages.refusal(4, RefusalCode.CHEATS_OFF, "no"),
        )
        assertMessage("""{ "event": "pause" }""", CompanionMessages.running(false))
        assertMessage("""{ "event": "resume" }""", CompanionMessages.running(true))
    }
}
