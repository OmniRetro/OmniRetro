package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineLogTest {
    private fun line(
        level: String,
        tag: String,
        message: String,
        pid: Int = 17056,
    ) = "12-28 09:17:30.001 $pid 17091 $level $tag: $message"

    @Test
    fun `keeps warnings and errors of the engine of that process`() {
        val lines =
            listOf(
                line("W", "Libretro Core", "core warning"),
                line("E", "libretrodroid", "driver error"),
                line("F", "Libretro Core", "fatal"),
                line("I", "Libretro Core", "info"),
                line("D", "libretrodroid", "debug"),
                line("E", "GLThread", "render"),
                line("E", "Libretro Core", "other process", pid = 1),
                "--------- beginning of main",
                "",
            )
        assertEquals(listOf("W core warning", "E driver error", "F fatal"), engineMessages(lines, 17056))
    }

    @Test
    fun `keeps a message holding colons whole`() {
        assertEquals(listOf("E a: b: c"), engineMessages(listOf(line("E", "Libretro Core", "a: b: c")), 17056))
    }

    @Test
    fun `keeps a repeated message once with its count at its first place`() {
        val lines =
            listOf("one", "two", "one", "one", "three", "two").map { line("W", "Libretro Core", it) }
        assertEquals(listOf("W one (x3)", "W two (x2)", "W three"), engineMessages(lines, 17056))
    }

    @Test
    fun `separates the same message of two levels`() {
        val lines = listOf(line("W", "Libretro Core", "m"), line("E", "Libretro Core", "m"))
        assertEquals(listOf("W m", "E m"), engineMessages(lines, 17056))
    }

    @Test
    fun `cuts a message at 300 characters`() {
        val message = engineMessages(listOf(line("W", "Libretro Core", "a".repeat(500))), 17056).single()
        assertEquals("W " + "a".repeat(300), message)
    }

    @Test
    fun `does not cut inside a surrogate pair`() {
        val text = "a".repeat(299) + "🎮" + "b"
        val message = engineMessages(listOf(line("W", "Libretro Core", text)), 17056).single()
        assertEquals("W " + "a".repeat(299), message)
    }

    @Test
    fun `keeps the first 50 and the last 150 of more than 200 messages`() {
        val lines = (1..260).map { line("W", "Libretro Core", "m$it") }
        val messages = engineMessages(lines, 17056)
        assertEquals(201, messages.size)
        assertEquals("W m1", messages.first())
        assertEquals("W m50", messages[49])
        assertEquals("... 60 messages left out ...", messages[50])
        assertEquals("W m111", messages[51])
        assertEquals("W m260", messages.last())
    }

    @Test
    fun `keeps exactly 200 messages whole`() {
        val lines = (1..200).map { line("W", "Libretro Core", "m$it") }
        val messages = engineMessages(lines, 17056)
        assertEquals(200, messages.size)
        assertFalse(messages.any { it.contains("left out") })
    }

    @Test
    fun `hides the folder of a path`() {
        val lines =
            listOf(
                line(
                    "E",
                    "Libretro Core",
                    "Cannot open /storage/emulated/0/My Roms/Jean Dupont/game.iso: no such file",
                ),
            )
        assertEquals(listOf("E Cannot open <folder>/game.iso: no such file"), engineMessages(lines, 17056))
    }

    @Test
    fun `hides document addresses`() {
        val line =
            line(
                "E",
                "libretrodroid",
                "open content://com.android.externalstorage.documents/tree/primary%3AMy%20Roms failed",
            )
        assertEquals(listOf("E open <address> failed"), engineMessages(listOf(line), 17056))
    }

    @Test
    fun `hides paths before cutting`() {
        val text = "/storage/" + "x".repeat(400) + "/game.iso"
        assertEquals(listOf("W <folder>/game.iso"), engineMessages(listOf(line("W", "Libretro Core", text)), 17056))
    }

    @Test
    fun `hides the folders of these paths and a last name without extension`() {
        val cases =
            mapOf(
                "/storage/emulated/0/My Roms/Jean Dupont/game.iso" to "<folder>/game.iso",
                "open \"/storage/emulated/0/My Roms/game.iso\" now" to "open \"<folder>/game.iso\" now",
                "path=/data/user/0/app/files/a b/save.srm" to "path=<folder>/save.srm",
                "[/sdcard/Roms/x.gb]" to "[<folder>/x.gb]",
                "file:/sdcard/Roms/x.gb" to "file:<folder>/x.gb",
                "/storage/My%20Roms/Jean%20Dupont/game.iso" to "<folder>/game.iso",
                "read /a/b/one.bin then /c/d e/two.bin" to "read <folder>/two.bin",
                "no file name in /storage/emulated/0/Roms/" to "no file name in <folder>",
                "/storage/emulated/0/Alice Private" to "<folder>",
                "open /storage/emulated/0/Alice Private: failed" to "open <folder>: failed",
                "'/a/b/Alice Private' and '/c/d/x.gb'" to "'<folder>' and '<folder>/x.gb'",
                "(/a/b/Alice Private) then [/c/My Roms/x.nes]" to "(<folder>) then [<folder>/x.nes]",
                "/a/b/game.too-long" to "<folder>",
                "Missing file for primary:Jane Example/Games/x.srm" to "Missing file for primary:<folder>/x.srm",
                "Cannot list 1A2B-3C4D:2024 Jane/Games: failed" to "Cannot list 1A2B-3C4D:<folder>: failed",
                "open failed: /storage/emulated/0/Games (Jane) Example/x.srm: ENOENT" to
                    "open failed: <folder>/x.srm: ENOENT",
                "at a.b.C.run(C.kt:12) in /a/b/x.gb" to "at a.b.C.run(C.kt:12) in <folder>/x.gb",
            )
        for ((input, expected) in cases) {
            assertEquals(expected, hidePathsAndAddresses(input))
        }
    }

    @Test
    fun `hides addresses with a scheme`() {
        assertEquals("a <address> b", hidePathsAndAddresses("a https://example.org/p?q=1 b"))
        assertEquals("x <address>' y", hidePathsAndAddresses("x file:///storage/a/b.gb' y"))
        assertEquals("\"<address>\"", hidePathsAndAddresses("\"content://doc/tree/a%20b\""))
    }

    @Test
    fun `hides email addresses`() {
        assertEquals("sent by <address> today", hidePathsAndAddresses("sent by jean.dupont+x@mail.example.com today"))
    }

    @Test
    fun `leaves relative paths and plain slashes alone`() {
        assertEquals("load a/b/c.bin", hidePathsAndAddresses("load a/b/c.bin"))
        assertEquals("speed 3 / 4 and 60/1", hidePathsAndAddresses("speed 3 / 4 and 60/1"))
        assertTrue(hidePathsAndAddresses("nothing here") == "nothing here")
    }

    @Test
    fun `hides a path after a comma or an angle bracket`() {
        assertEquals("open,<folder>/game.iso", hidePathsAndAddresses("open,/storage/emulated/0/Jean Dupont/game.iso"))
        assertEquals("<<folder>/game.iso>", hidePathsAndAddresses("</storage/Jean Dupont/game.iso>"))
    }

    @Test
    fun `hides a folder name that holds an apostrophe a colon or a bracket`() {
        assertEquals("open <folder>/game.iso", hidePathsAndAddresses("open /storage/Jean's Roms/Alice/game.iso"))
        assertEquals("open <folder>/game.iso", hidePathsAndAddresses("open /storage/PS2:Alice/Private/game.iso"))
        assertEquals(
            "open '<folder>/game.iso': denied",
            hidePathsAndAddresses("open '/storage/Alice/game.iso': denied"),
        )
        assertEquals("<folder>/game.iso", hidePathsAndAddresses("/storage/Roms (Alice)/Private/game.iso"))
    }

    @Test
    fun `crash messages keep every level of the engine, libc and the Android runtime of the dead process`() {
        val lines =
            listOf(
                line("I", "Libretro Core", "info"),
                line("D", "libretrodroid", "debug"),
                line("F", "libc", "Fatal signal 11 (SIGSEGV)"),
                line("E", "AndroidRuntime", "FATAL EXCEPTION: GLThread"),
                line("E", "GLThread", "render"),
                line("I", "Libretro Core", "other process", pid = 1),
            )
        assertEquals(
            listOf(
                "I Libretro Core: info",
                "D libretrodroid: debug",
                "F libc: Fatal signal 11 (SIGSEGV)",
                "E AndroidRuntime: FATAL EXCEPTION: GLThread",
            ),
            crashEngineMessages(lines, 17056),
        )
    }

    @Test
    fun `crash messages keep repeated lines and the last ones only`() {
        val lines = (1..400).map { line("I", "Libretro Core", "same $it") } + line("I", "Libretro Core", "same 400")
        val messages = crashEngineMessages(lines, 17056)
        assertEquals(CRASH_LOG_LINES, messages.size)
        assertEquals("I Libretro Core: same 400", messages.last())
        assertEquals("I Libretro Core: same 400", messages[messages.size - 2])
    }

    @Test
    fun `crash messages hide folders`() {
        val lines = listOf(line("I", "Libretro Core", "open /storage/emulated/0/Roms/game.gba"))
        assertEquals(listOf("I Libretro Core: open <folder>/game.gba"), crashEngineMessages(lines, 17056))
    }

    @Test
    fun `tombstone messages keep the engine lines of the process with their level`() {
        val logs =
            listOf(
                TombstoneLog(6, 17056, "libretrodroid", "boom at /data/user/0/app/files/x.so"),
                TombstoneLog(4, 17056, "GLThread", "render"),
                TombstoneLog(4, 1, "libretrodroid", "other process"),
                TombstoneLog(9, 17056, "libc", "odd level"),
            )
        assertEquals(
            listOf("E libretrodroid: boom at <folder>/x.so", "? libc: odd level"),
            tombstoneEngineMessages(logs, 17056),
        )
    }

    @Test
    fun `a diagnostic keeps every message of the engine and the warnings of the others`() {
        val lines =
            listOf(
                line("I", "Libretro Core", "Loading /storage/emulated/0/Games/toad.3ds"),
                line("D", "libretrodroid", "debug"),
                line("W", "vulkan", "driver warning"),
                line("I", "ViewRootImpl", "noise"),
                line("E", "vulkan", "other process", pid = 1),
            )
        val kept =
            listOf(
                "I Libretro Core: Loading <folder>/toad.3ds",
                "D libretrodroid: debug",
                "W vulkan: driver warning",
            )
        assertEquals(kept, diagnosticMessages(lines, 17056))
    }

    @Test
    fun `a long diagnostic keeps its first and its last messages`() {
        val messages = diagnosticMessages((1..1000).map { line("I", "Libretro Core", "m$it") }, 17056)
        assertEquals(401, messages.size)
        assertEquals("I Libretro Core: m1", messages.first())
        assertEquals("... 600 messages left out ...", messages[150])
        assertEquals("I Libretro Core: m751", messages[151])
        assertEquals("I Libretro Core: m1000", messages.last())
    }

    @Test
    fun `a diagnostic without any line has no message`() {
        assertEquals(emptyList<String>(), diagnosticMessages(emptyList(), 17056))
    }
}
