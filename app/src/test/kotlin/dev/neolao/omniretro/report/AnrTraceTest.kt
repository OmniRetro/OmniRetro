package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class AnrTraceTest {
    private val anr =
        """
        ----- pid 4321 at 2026-12-29 10:00:00 -----
        Cmd line: dev.neolao.omniretro:game

        "Binder:1" prio=5 tid=2 Native
          | group="main" sCount=1
          native: #00 pc 000000000009c0a4  /apex/com.android.runtime/lib64/bionic/libc.so (syscall+28) (BuildId: abc)
          native: #01 pc 0000000000001f00  /data/app/x/lib/arm64/libfoo.so (std::operator/(int)+28) (BuildId: def)

        "main" prio=5 tid=1 Waiting
          | group="main" sCount=1 handle=0x7
          at java.lang.Object.wait(Native method)
          at dev.neolao.Foo.bar(Foo.kt:12)
          - waiting on <0x1> (a java.lang.Object) held by /storage/emulated/0/Roms/secret.gba
        """.trimIndent()

    @Test
    fun `keeps the main thread of a frozen app first, without attributes or command line`() {
        val threads = anrThreads(anr, maxThreads = 10)
        assertEquals("\"main\" prio=5 tid=1 Waiting", threads[0].first())
        assertEquals("\"Binder:1\" prio=5 tid=2 Native", threads[1].first())
        val all = threads.flatten().joinToString("\n")
        assertTrue(all.contains("native: #00 pc 000000000009c0a4  libc.so (syscall+28) (BuildId: abc)"))
        assertTrue(all.contains("at dev.neolao.Foo.bar(Foo.kt:12)"))
        assertFalse(all.contains("Cmd line"))
        assertFalse(all.contains("sCount"))
    }

    @Test
    fun `cuts a path to its file name and keeps a function name such as operator slash readable`() {
        val all = anrThreads(anr, maxThreads = 10).flatten().joinToString("\n")
        assertTrue(all.contains("libfoo.so (std::operator/(int)+28) (BuildId: def)"))
        assertFalse(all.contains("/apex/"))
    }

    @Test
    fun `leaves no folder in a stack line`() {
        val all = anrThreads(anr, maxThreads = 10).flatten().joinToString("\n")
        assertFalse(all.contains("/storage/emulated"))
        assertFalse(all.contains("/data/app"))
    }

    @Test
    fun `limits the threads of a frozen app`() {
        val many = (1..30).joinToString("\n") { "\"t$it\" prio=5 tid=$it Native\n  at a.B.c(B.kt:1)\n" }
        assertEquals(5, anrThreads(many, maxThreads = 5).size)
        assertTrue(anrThreads("", maxThreads = 5).isEmpty())
    }

    @Test
    fun `reads the threads from a stream`() {
        val threads = anrThreadsOf(ByteArrayInputStream(anr.toByteArray()), maxThreads = 10)
        assertEquals(2, threads.size)
    }
}
