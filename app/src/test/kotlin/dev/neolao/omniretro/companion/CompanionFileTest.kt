package dev.neolao.omniretro.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionFileTest {
    private val snes = COMPANION_CONSOLES.getValue("snes")

    private fun read(zip: ByteArray): CompanionReading = readCompanion(zip.inputStream(), snes)

    private fun readManifest(manifest: String): CompanionReading = read(companionZip(manifest))

    private fun assertDamaged(reading: CompanionReading) =
        assertTrue("not damaged: $reading", reading is CompanionReading.Damaged)

    @Test
    fun `reads the files and the changes of a companion`() {
        val companion = (read(companionZip()) as CompanionReading.Ready).companion

        assertEquals("<p>", companion.files.getValue("index.html").toString(Charsets.UTF_8))
        assertEquals(setOf(MemoryPlace(0x7E0202, 1)), companion.changes.getValue("choose").places)
        assertEquals(setOf(MemoryPlace(0x7EF360, 2)), companion.changes.getValue("rich").places)
    }

    @Test
    fun `a companion names the versions of the game it is made for`() {
        val companion = (read(companionZip()) as CompanionReading.Ready).companion

        assertTrue(companion.manifest.suits("supernintendo", ZELDA_CRC))
        assertFalse(companion.manifest.suits("supernintendo", 0x12345678))
        assertFalse(companion.manifest.suits("megadrive", ZELDA_CRC))
    }

    @Test
    fun `a companion that names no game suits the game it is put beside`() {
        val manifest = """{ "api": 1, "name": "Any", "games": [] }"""
        val companion = (readManifest(manifest) as CompanionReading.Ready).companion

        assertTrue(companion.manifest.suits("supernintendo", 0x12345678))
        assertTrue(companion.changes.isEmpty())
    }

    @Test
    fun `a companion made for a later version of the format is not damaged`() {
        assertEquals(CompanionReading.NewerFormat, readManifest("""{ "api": 2, "games": [] }"""))
        assertEquals(CompanionReading.NewerFormat, readManifest("""{ "api": 2 }"""))
    }

    @Test
    fun `a file that is not a zip is damaged`() {
        assertDamaged(read("not a zip".toByteArray()))
        assertDamaged(read(companionZip().copyOf(60)))
    }

    @Test
    fun `a companion without its page or its description is damaged`() {
        assertDamaged(read(zipOf("companion.json" to MANIFEST.toByteArray())))
        assertDamaged(read(zipOf("index.html" to ByteArray(1))))
    }

    @Test
    fun `a description that cannot be understood is damaged`() {
        assertDamaged(readManifest("{"))
        assertDamaged(readManifest("[1]"))
        assertDamaged(readManifest("""{ "games": [] }"""))
        assertDamaged(readManifest("""{ "api": 0, "games": [] }"""))
        assertDamaged(readManifest("""{ "api": 1, "games": {} }"""))
        assertDamaged(readManifest("[".repeat(200_000)))
    }

    @Test
    fun `a change of a value that does not exist, of an unknown type or outside the memory is damaged`() {
        fun withValue(value: String) =
            readManifest(
                """{ "api": 1, "games": [], "values": { $value }, "changes": { "c": { "values": ["v"] } } }""",
            )

        assertTrue(withValue(""""v": { "at": "0x7E0000", "type": "u8" }""") is CompanionReading.Ready)
        assertDamaged(withValue(""""w": { "at": "0x7E0000", "type": "u8" }"""))
        assertDamaged(withValue(""""v": { "at": "0x7E0000", "type": "u64" }"""))
        assertDamaged(withValue(""""v": { "at": "here", "type": "u8" }"""))
        assertDamaged(withValue(""""v": { "at": "0x7FFFFF", "type": "u16" }"""))
        assertDamaged(withValue(""""v": { "at": "0x7DFFFF", "type": "u8" }"""))
    }

    @Test
    fun `a file over 8 MB or files over 32 MB together are damaged`() {
        val big = ByteArray(8 * 1024 * 1024)
        val page = "index.html" to ByteArray(1)
        val description = "companion.json" to MANIFEST.toByteArray()

        assertTrue(read(zipOf(page, description, "a" to big)) is CompanionReading.Ready)
        assertDamaged(read(zipOf(page, description, "a" to big + 0)))
        assertDamaged(read(zipOf(page, description, "a" to big, "b" to big, "c" to big, "d" to big)))
    }

    @Test
    fun `the description is read without the rest of the file`() {
        val zip = zipOf("companion.json" to MANIFEST.toByteArray(), "index.html" to ByteArray(100_000) { it.toByte() })

        assertTrue(readManifestIn(zip.copyOf(zip.size / 2).inputStream())!!.isFor("supernintendo", ZELDA_CRC))
        assertNull(readManifestIn(zipOf("index.html" to ByteArray(1)).inputStream()))
        assertNull(readManifestIn("not a zip".toByteArray().inputStream()))
    }

    @Test
    fun `the author is empty when the companion names none`() {
        val signed = zipOf("companion.json" to """{ "api": 1, "author": "Ada", "games": [] }""".toByteArray())
        val anonymous = zipOf("companion.json" to """{ "api": 1, "games": [] }""".toByteArray())

        assertEquals("Ada", readManifestIn(signed.inputStream())!!.author)
        assertEquals("", readManifestIn(anonymous.inputStream())!!.author)
    }
}
