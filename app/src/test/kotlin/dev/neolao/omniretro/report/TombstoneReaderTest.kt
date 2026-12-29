package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream

class TombstoneReaderTest {
    private fun frame(
        relPc: Long,
        function: String,
        offset: Long,
        file: String,
        buildId: String,
    ) = WireWriter()
        .varint(1, relPc)
        .varint(2, 0x7000_0000L + relPc)
        .text(4, function)
        .varint(5, offset)
        .text(6, file)
        .text(8, buildId)

    private fun thread(
        id: Int,
        name: String,
        vararg frames: WireWriter,
    ): WireWriter {
        val thread = WireWriter().varint(1, id.toLong()).text(2, name)
        thread.message(3, WireWriter().text(1, "x0").varint(2, 0x1234))
        thread.text(7, "note one")
        for (frame in frames) {
            thread.message(4, frame)
        }
        thread.message(5, WireWriter().text(1, "x0").bytes(4, ByteArray(64) { 7 }))
        return thread
    }

    private fun entry(
        id: Int,
        thread: WireWriter,
    ) = WireWriter().varint(1, id.toLong()).message(2, thread)

    private fun tombstone(): ByteArray =
        WireWriter()
            .varint(1, 1)
            .text(2, "google/pixel/fingerprint")
            .varint(5, 4321)
            .varint(6, 4400)
            .varint(7, 10234)
            .text(8, "u:r:untrusted_app:s0")
            .text(9, "/data/app/secret/base.apk")
            .message(
                10,
                WireWriter()
                    .varint(1, 11)
                    .text(2, "SIGSEGV")
                    .varint(3, 1)
                    .text(4, "SEGV_MAPERR")
                    .varint(8, 1)
                    .varint(9, 0x10),
            ).text(14, "Abort message: bad thing")
            .message(15, WireWriter().text(1, "null pointer dereference"))
            .message(21, WireWriter().text(1, "state").text(2, "loading"))
            .message(
                16,
                entry(
                    4400,
                    thread(
                        4400,
                        "GLThread",
                        frame(0x9c0a4, "syscall", 28, "/apex/com.android.runtime/lib64/bionic/libc.so", "abc123"),
                        frame(0x1f00, "retro_run", 12, "/data/app/x/lib/arm64/libmgba_libretro_android.so", "def456"),
                    ),
                ),
            ).message(16, entry(4321, thread(4321, "main", frame(0x10, "poll", 0, "libc.so", "abc123"))))
            .message(17, WireWriter().varint(1, 1).text(7, "/data/secret/map"))
            .message(
                18,
                WireWriter().text(1, "main").message(
                    2,
                    WireWriter()
                        .text(1, "12-28 09:17:30")
                        .varint(2, 4321)
                        .varint(3, 4400)
                        .varint(4, 6)
                        .text(5, "libretrodroid")
                        .text(6, "boom"),
                ),
            ).message(19, WireWriter().varint(1, 3).text(2, "/data/secret/rom.gba"))
            .build()

    private fun read(bytes: ByteArray) = readTombstone(ByteArrayInputStream(bytes))

    @Test
    fun `reads the signal, the abort message, the causes and the crash details`() {
        val result = read(tombstone())
        assertEquals("SIGSEGV", result.signalName)
        assertEquals(11, result.signalNumber)
        assertEquals("SEGV_MAPERR", result.signalCodeName)
        assertEquals(0x10L, result.faultAddress)
        assertEquals("Abort message: bad thing", result.abortMessage)
        assertEquals(listOf("null pointer dereference"), result.causes)
        assertEquals(listOf("state" to "loading"), result.crashDetails)
        assertTrue(result.complete)
    }

    @Test
    fun `reads the frames of the crashed thread with their fields`() {
        val result = read(tombstone())
        val crashed = result.crashedThread!!
        assertEquals("GLThread", crashed.name)
        assertEquals(listOf("note one"), crashed.notes)
        assertEquals(
            TombstoneFrame(0x9c0a4, "syscall", 28, "/apex/com.android.runtime/lib64/bionic/libc.so", "abc123"),
            crashed.frames[0],
        )
        assertEquals(listOf("x0" to 0x1234L), crashed.registers)
        assertEquals(listOf("main"), result.otherThreads.map { it.name })
    }

    @Test
    fun `keeps the log lines and ignores the memory dumps, maps, open files and command line`() {
        val result = read(tombstone())
        assertEquals(listOf(TombstoneLog(6, 4321, "libretrodroid", "boom")), result.logs)
        val text = result.toString()
        assertFalse(text.contains("secret"))
        assertFalse(text.contains("untrusted_app"))
    }

    @Test
    fun `skips unknown fields of every wire type`() {
        val bytes =
            WireWriter()
                .varint(900, 5)
                .fixed64(901, 77)
                .text(902, "future")
                .message(10, WireWriter().text(2, "SIGABRT").varint(77, 1).text(78, "later"))
                .build()
        val result = read(bytes)
        assertEquals("SIGABRT", result.signalName)
        assertTrue(result.complete)
    }

    @Test
    fun `keeps what was read of a truncated message`() {
        val whole = tombstone()
        val result = read(whole.copyOf(whole.size / 2))
        assertEquals("SIGSEGV", result.signalName)
        assertFalse(result.complete)
        assertTrue(result.crashedThread == null || result.crashedThread!!.frames.size <= 2)
    }

    @Test
    fun `reads an empty stream as an empty tombstone`() {
        val result = read(ByteArray(0))
        assertNull(result.signalName)
        assertNull(result.crashedThread)
        assertTrue(result.otherThreads.isEmpty())
        assertTrue(result.complete)
    }

    @Test
    fun `keeps what was read when the stream fails`() {
        val good = WireWriter().text(14, "abort").build()
        val failing =
            object : InputStream() {
                private var position = 0

                override fun read(): Int {
                    if (position < good.size) {
                        return good[position++].toInt() and 0xff
                    }
                    throw java.io.IOException("broken")
                }
            }
        val result = readTombstone(failing)
        assertEquals("abort", result.abortMessage)
        assertFalse(result.complete)
    }

    @Test
    fun `stops at a malformed field`() {
        val bytes = WireWriter().text(14, "abort").build() + byteArrayOf(0x0b)
        val result = read(bytes)
        assertEquals("abort", result.abortMessage)
        assertFalse(result.complete)
    }

    @Test
    fun `reads at most the size limit`() {
        val big = ByteArray(TRACE_LIMIT_BYTES + 100) { 0 }
        val result = read(WireWriter().text(14, "abort").build() + big)
        assertEquals("abort", result.abortMessage)
        assertFalse(result.complete)
    }

    @Test
    fun `keeps what comes before a field whose length is not possible`() {
        val broken = WireWriter().text(14, "abort").build() + WireWriter().varint(2, -1L).build()
        broken[7] = ((2 shl 3) or 2).toByte()

        val read = readTombstone(ByteArrayInputStream(broken))

        assertEquals("abort", read.abortMessage)
        assertFalse(read.complete)
    }

    @Test
    fun `survives a length near the largest number`() {
        val huge = byteArrayOf(0x72) + ByteArray(8) { 0xff.toByte() } + byteArrayOf(0x7f)
        val signal = WireWriter().message(10, WireWriter().text(2, "SIGABRT")).build()
        val result = read(signal + huge)
        assertEquals("SIGABRT", result.signalName)
        assertFalse(result.complete)
    }

    @Test
    fun `reads the architecture with its address width`() {
        val result = read(WireWriter().varint(1, 1).build())
        assertEquals(Architecture.ARM64, result.architecture)
        assertEquals(16, result.architecture!!.addressDigits)
        assertEquals(8, Architecture.ARM32.addressDigits)
    }
}
