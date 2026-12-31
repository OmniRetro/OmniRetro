package dev.neolao.omniretro.bios

import dev.neolao.omniretro.folder.SCRATCH_PREFIX
import dev.neolao.omniretro.library.FakeReadTree
import dev.neolao.omniretro.rom.Ps2BiosProblem
import dev.neolao.omniretro.rom.Ps2BiosRefusal
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.InputStream

private const val MIB = 1024 * 1024

/** A BIOS image as PCSX2 reads it: a ROM directory whose entries give the version of the BIOS and the stamp of its build. */
private fun biosImage(
    size: Int = 4 * MIB,
    version: String = "0200EC20040614",
    lastFile: Int = 16,
    stamp: String = "20040614-100000",
    withVersion: Boolean = true,
    fill: Byte = 0,
): ByteArray {
    val bytes = ByteArray(size) { fill }
    var at = 0x1000
    val names = mutableListOf("RESET" to 0x1000, "ROMDIR" to 0x50, "EXTINFO" to 0x20)
    if (withVersion) {
        names += "ROMVER" to 0x0E
    }
    names += "OTHER" to lastFile
    for ((name, length) in names) {
        name.toByteArray().copyInto(bytes, at)
        for (i in 0..3) {
            bytes[at + 12 + i] = (length shr (8 * i)).toByte()
        }
        at += 16
    }
    stamp.toByteArray().copyInto(bytes, 0x1060)
    version.toByteArray().copyInto(bytes, 0x1070)
    return bytes
}

class Ps2BiosTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun refused(
        bytes: ByteArray,
        reason: Ps2BiosRefusal,
    ) = assertEquals(Ps2BiosCheck.Refused(reason), checkPs2Bios(bytes))

    @Test
    fun `reads the version, the zone and the date of a BIOS`() {
        assertEquals(Ps2BiosCheck.Good("02.00", Ps2Zone.Europe, "2004-06-14"), checkPs2Bios(biosImage()))
        assertEquals(
            Ps2BiosCheck.Good("01.60", Ps2Zone.Japan, "2002-08-09"),
            checkPs2Bios(biosImage(size = 8 * MIB, version = "0160JC20020809")),
        )
    }

    @Test
    fun `refuses a PlayStation 1 BIOS, whether by its size or by its build stamp`() {
        refused(ByteArray(512 * 1024), Ps2BiosRefusal.Ps1Bios)
        refused(biosImage(stamp = "20111012-094243"), Ps2BiosRefusal.Ps1Bios)
    }

    @Test
    fun `refuses a file too small or too big`() {
        refused(ByteArray(100), Ps2BiosRefusal.TooSmall)
        refused(ByteArray(4 * MIB - 1), Ps2BiosRefusal.TooSmall)
        refused(ByteArray(8 * MIB + 1), Ps2BiosRefusal.TooBig)
    }

    @Test
    fun `accepts the smallest and the biggest size`() {
        assertTrue(checkPs2Bios(biosImage(size = 4 * MIB)) is Ps2BiosCheck.Good)
        assertTrue(checkPs2Bios(biosImage(size = 8 * MIB)) is Ps2BiosCheck.Good)
    }

    @Test
    fun `refuses a file that has no ROM directory`() {
        refused(ByteArray(4 * MIB), Ps2BiosRefusal.NotBios)
        refused(ByteArray(4 * MIB) { 0x5A }, Ps2BiosRefusal.NotBios)
    }

    @Test
    fun `refuses a BIOS whose version cannot be read`() {
        refused(biosImage(withVersion = false), Ps2BiosRefusal.Damaged)
    }

    @Test
    fun `refuses a BIOS cut short`() {
        refused(biosImage(lastFile = 5 * MIB), Ps2BiosRefusal.Incomplete)
    }

    @Test
    fun `refuses the BIOS of an arcade board`() {
        refused(biosImage(version = "0200TC20040614"), Ps2BiosRefusal.ArcadeBoard)
    }

    @Test
    fun `gives the region a serial plays in`() {
        for (serial in listOf("SLES-54355", "SCES-50001", "SLED-52000", "SCED-50001")) {
            assertEquals(serial, Ps2Region.Europe, ps2RegionOf(serial))
        }
        for (serial in listOf("SLUS-20001", "SCUS-97100", "SLUD-20001")) {
            assertEquals(serial, Ps2Region.Usa, ps2RegionOf(serial))
        }
        for (serial in listOf("SLPS-25001", "SLPM-65002", "SCPS-15001", "SCAJ-20001", "SLKA-25001", "SCKA-20001")) {
            assertEquals(serial, Ps2Region.JapanAsia, ps2RegionOf(serial))
        }
    }

    @Test
    fun `gives no region for an empty, unknown or odd serial`() {
        for (serial in listOf("", "GALE", "ULUS-10041", "SLXX-1", "S")) {
            assertNull(serial, ps2RegionOf(serial))
        }
    }

    private fun file(
        name: String,
        check: Ps2BiosCheck,
    ) = Ps2BiosFile(name, "id-$name", 4L * MIB, 1L, check)

    private fun good(
        name: String,
        version: String,
        zone: Ps2Zone,
    ) = file(name, Ps2BiosCheck.Good(version, zone, "2004-06-14"))

    @Test
    fun `chooses the BIOS of the region of the game before a newer one`() {
        val files =
            listOf(
                good("jp.bin", "02.20", Ps2Zone.Japan),
                good("us.bin", "02.30", Ps2Zone.Usa),
                good("eu.bin", "02.00", Ps2Zone.Europe),
            )

        assertEquals("eu.bin", chooseBios(files, Ps2Region.Europe)?.name)
        assertEquals("us.bin", chooseBios(files, Ps2Region.Usa)?.name)
        assertEquals("jp.bin", chooseBios(files, Ps2Region.JapanAsia)?.name)
    }

    @Test
    fun `chooses the newest version when the region does not decide`() {
        val files =
            listOf(
                good("a.bin", "02.20", Ps2Zone.Europe),
                good("b.bin", "02.50", Ps2Zone.Usa),
                good("c.bin", "01.60", Ps2Zone.Japan),
            )

        assertEquals("b.bin", chooseBios(files, null)?.name)
        assertEquals("a.bin", chooseBios(files, Ps2Region.Europe)?.name)
        assertEquals(
            "b.bin",
            chooseBios(
                listOf(good("a.bin", "02.20", Ps2Zone.Europe), good("b.bin", "02.50", Ps2Zone.Europe)),
                Ps2Region.Europe,
            )?.name,
        )
    }

    @Test
    fun `chooses the BIOS of another region when none is of the region of the game`() {
        val files = listOf(good("us.bin", "02.30", Ps2Zone.Usa), good("jp.bin", "02.20", Ps2Zone.Japan))

        assertEquals("us.bin", chooseBios(files, Ps2Region.Europe)?.name)
    }

    @Test
    fun `chooses by name when region and version are the same, whatever the order of the files`() {
        val b = good("b.bin", "02.20", Ps2Zone.Europe)
        val a = good("a.bin", "02.20", Ps2Zone.Europe)

        assertEquals("a.bin", chooseBios(listOf(b, a), Ps2Region.Europe)?.name)
        assertEquals("a.bin", chooseBios(listOf(a, b), Ps2Region.Europe)?.name)
    }

    @Test
    fun `chooses nothing among refused files or no file`() {
        assertNull(chooseBios(emptyList(), Ps2Region.Europe))
        assertNull(chooseBios(listOf(file("x.bin", Ps2BiosCheck.Refused(Ps2BiosRefusal.Damaged))), null))
    }

    @Test
    fun `leaves out the good BIOS files no game starts with, and keeps the order and the refused ones`() {
        val oldUs = good("scph39001.bin", "01.60", Ps2Zone.Usa)
        val us = good("us.bin", "02.30", Ps2Zone.Usa)
        val eu = good("eu.bin", "02.00", Ps2Zone.Europe)
        val refused = file("x.bin", Ps2BiosCheck.Refused(Ps2BiosRefusal.Damaged))

        assertEquals(listOf(us), withoutUnusedBios(listOf(oldUs, us)))
        assertEquals(listOf(refused, eu, us), withoutUnusedBios(listOf(refused, eu, oldUs, us)))
        assertEquals(emptyList<Ps2BiosFile>(), withoutUnusedBios(emptyList()))
    }

    @Test
    fun `keeps a BIOS of no region only when the games of an unknown region start with it`() {
        val us = good("us.bin", "02.00", Ps2Zone.Usa)
        val newer = good("other.bin", "02.20", Ps2Zone.Other)
        val older = good("other.bin", "01.60", Ps2Zone.Other)

        assertEquals(listOf(us, newer), withoutUnusedBios(listOf(us, newer)))
        assertEquals(listOf(us), withoutUnusedBios(listOf(us, older)))
    }

    private fun treeWith(vararg files: Pair<String, ByteArray>): FakeReadTree {
        val tree = FakeReadTree()
        for ((path, bytes) in files) {
            tree.put(path, bytes)
        }
        return tree
    }

    private fun listed(scan: Ps2BiosScan) = (scan as Ps2BiosScan.Listed).files

    @Test
    fun `finds the BIOS files of the folder and of its subfolders and says what each is`() {
        val tree =
            treeWith(
                "scph70012.bin" to biosImage(),
                "ps2/deep/SCPH-50004.bin" to biosImage(size = 8 * MIB, version = "0200EC20040614"),
                "scph10000.bin" to ByteArray(512 * 1024),
                "notes.txt" to ByteArray(10),
            )

        val files = listed(Ps2BiosScanner {}.scan(tree)).sortedBy { it.name }

        assertEquals(listOf("SCPH-50004.bin", "scph10000.bin", "scph70012.bin"), files.map { it.name })
        assertEquals(Ps2BiosCheck.Refused(Ps2BiosRefusal.Ps1Bios), files[1].check)
        assertTrue(files[0].check is Ps2BiosCheck.Good)
        assertTrue(files[2].check is Ps2BiosCheck.Good)
    }

    @Test
    fun `reads any file of a BIOS size whatever its name, but not the small companions or the big files`() {
        val tree =
            treeWith(
                "dump.rom" to biosImage(),
                "SCPH-70012.nvm" to ByteArray(1024),
                "SCPH-70012.mec" to ByteArray(4),
                "scph5501.bin" to ByteArray(512 * 1024),
                "movie.iso" to ByteArray(9 * MIB),
            )

        val files = listed(Ps2BiosScanner {}.scan(tree))

        assertEquals(listOf("dump.rom"), files.map { it.name })
    }

    @Test
    fun `refuses an archive named like a PlayStation 2 BIOS without reading it`() {
        val tree = treeWith("ps2_bios.zip" to ByteArray(3 * MIB), "photos.zip" to ByteArray(3 * MIB))

        val files = listed(Ps2BiosScanner {}.scan(tree))

        assertEquals(
            listOf(
                Ps2BiosFile("ps2_bios.zip", "ps2_bios.zip", 3L * MIB, 1L, Ps2BiosCheck.Refused(Ps2BiosRefusal.Archive)),
            ),
            files,
        )
        assertEquals(emptyList<String>(), tree.opened)
    }

    @Test
    fun `an empty folder has no BIOS and a folder with only companions neither`() {
        assertEquals(emptyList<Ps2BiosFile>(), listed(Ps2BiosScanner {}.scan(FakeReadTree())))
        assertEquals(emptyList<Ps2BiosFile>(), listed(Ps2BiosScanner {}.scan(treeWith("a.nvm" to ByteArray(10)))))
    }

    @Test
    fun `reads a file again only when its size or its date changed`() {
        val scanner = Ps2BiosScanner {}
        val tree = treeWith("scph70012.bin" to biosImage())

        scanner.scan(tree)
        val again = listed(scanner.scan(tree))

        assertEquals(listOf("scph70012.bin"), tree.opened)
        assertTrue(again.single().check is Ps2BiosCheck.Good)

        tree.put("scph70012.bin", biosImage(version = "0250EC20060101"), lastModified = 2L)
        val changed = listed(scanner.scan(tree))

        assertEquals(listOf("scph70012.bin", "scph70012.bin"), tree.opened)
        assertEquals(Ps2BiosCheck.Good("02.50", Ps2Zone.Europe, "2006-01-01"), changed.single().check)
    }

    @Test
    fun `reads a file again when its size changed and its date did not`() {
        val scanner = Ps2BiosScanner {}
        val tree = treeWith("a.bin" to biosImage(size = 4 * MIB))
        scanner.scan(tree)

        tree.put("a.bin", biosImage(size = 5 * MIB))
        scanner.scan(tree)

        assertEquals(2, tree.opened.size)
    }

    @Test
    fun `forgets a file that is gone`() {
        val scanner = Ps2BiosScanner {}
        val tree = treeWith("a.bin" to biosImage())
        scanner.scan(tree)
        tree.files.clear()

        assertEquals(emptyList<Ps2BiosFile>(), listed(scanner.scan(tree)))
    }

    @Test
    fun `an unlistable folder or an unreadable file makes the scan unreachable`() {
        val unlistable = treeWith("sub/a.bin" to biosImage())
        unlistable.unlistable += "sub"
        val unreadable = treeWith("a.bin" to biosImage())
        unreadable.unreadable += "a.bin"

        assertEquals(Ps2BiosScan.Unreachable, Ps2BiosScanner {}.scan(unlistable))
        assertEquals(Ps2BiosScan.Unreachable, Ps2BiosScanner {}.scan(unreadable))
    }

    private val biosDir get() = File(tmp.root, "armsx2/pcsx2/bios")

    private fun source(bytes: Map<String, ByteArray>): (Ps2BiosFile) -> InputStream =
        {
            bytes.getValue(it.name).inputStream()
        }

    private fun prepare(
        scan: Ps2BiosScan?,
        region: Ps2Region? = null,
        open: (Ps2BiosFile) -> InputStream,
    ) = preparePs2Bios(scan, region, File(tmp.root, "armsx2"), open)

    private fun scanOf(vararg files: Ps2BiosFile) = Ps2BiosScan.Listed(files.toList())

    @Test
    fun `puts the chosen BIOS in the folder of the core`() {
        val image = biosImage()
        val chosen = good("scph70012.bin", "02.00", Ps2Zone.Europe)

        val result = prepare(scanOf(chosen), open = source(mapOf("scph70012.bin" to image)))

        assertEquals(Ps2BiosPreparation.Ready, result)
        assertArrayEquals(image, File(biosDir, "scph70012.bin").readBytes())
    }

    @Test
    fun `puts the BIOS of the region of the game and removes the other ones, keeping what the core writes`() {
        val eu = biosImage(version = "0200EC20040614")
        val us = biosImage(version = "0230AC20050101")
        biosDir.mkdirs()
        File(biosDir, "old-bios.bin").writeBytes(us)
        File(biosDir, "SCPH-70012.nvm").writeBytes(byteArrayOf(1, 2))
        File(biosDir, "SCPH-70012.mec").writeBytes(byteArrayOf(3))
        File(biosDir, SCRATCH_PREFIX + "partial.bin").writeBytes(ByteArray(1000))
        File(biosDir, SCRATCH_PREFIX + "whole.bin").writeBytes(eu)
        val files = scanOf(good("us.bin", "02.30", Ps2Zone.Usa), good("eu.bin", "02.00", Ps2Zone.Europe))

        val result = prepare(files, Ps2Region.Europe, source(mapOf("us.bin" to us, "eu.bin" to eu)))

        assertTrue(result is Ps2BiosPreparation.Ready)
        assertEquals(listOf("SCPH-70012.mec", "SCPH-70012.nvm", "eu.bin"), biosDir.list()!!.sorted())
    }

    @Test
    fun `does not write a BIOS that is already in place`() {
        val image = biosImage()
        val chosen = good("a.bin", "02.00", Ps2Zone.Europe)
        prepare(scanOf(chosen), open = source(mapOf("a.bin" to image)))
        val target = File(biosDir, "a.bin")
        target.setLastModified(1_000_000_000L)

        prepare(scanOf(chosen), open = source(mapOf("a.bin" to image)))

        assertEquals(1_000_000_000L, target.lastModified())
    }

    @Test
    fun `replaces a BIOS of the same name whose content differs`() {
        val chosen = good("a.bin", "02.00", Ps2Zone.Europe)
        prepare(scanOf(chosen), open = source(mapOf("a.bin" to biosImage(fill = 1))))
        val newer = biosImage(fill = 2)

        prepare(scanOf(chosen), open = source(mapOf("a.bin" to newer)))

        assertArrayEquals(newer, File(biosDir, "a.bin").readBytes())
    }

    @Test
    fun `a copy that fails leaves the BIOS in place and no scratch file`() {
        val chosen = good("a.bin", "02.00", Ps2Zone.Europe)
        val before = biosImage(fill = 1)
        prepare(scanOf(chosen), open = source(mapOf("a.bin" to before)))

        val result =
            prepare(scanOf(chosen)) {
                object : InputStream() {
                    var count = 0

                    override fun read(): Int {
                        if (count++ > 1000) {
                            throw IOException("provider gone")
                        }
                        return 7
                    }
                }
            }

        assertEquals(Ps2BiosPreparation.Failed(Ps2BiosProblem.CopyFailed), result)
        assertArrayEquals(before, File(biosDir, "a.bin").readBytes())
        assertEquals(listOf("a.bin"), biosDir.list()!!.toList())
    }

    @Test
    fun `a copy that fails keeps the BIOS of another name used until then`() {
        prepare(scanOf(good("old.bin", "02.00", Ps2Zone.Europe)), open = source(mapOf("old.bin" to biosImage())))

        val result = prepare(scanOf(good("new.bin", "02.30", Ps2Zone.Europe))) { throw IOException("provider gone") }

        assertEquals(Ps2BiosPreparation.Failed(Ps2BiosProblem.CopyFailed), result)
        assertEquals(listOf("old.bin"), biosDir.list()!!.toList())
    }

    @Test
    fun `a copy shorter than the file seen is a failure`() {
        val chosen = good("a.bin", "02.00", Ps2Zone.Europe)

        val result = prepare(scanOf(chosen)) { ByteArray(1000).inputStream() }

        assertEquals(Ps2BiosPreparation.Failed(Ps2BiosProblem.CopyFailed), result)
        assertFalse(File(biosDir, "a.bin").exists())
        assertEquals(emptyList<String>(), biosDir.list()!!.toList())
    }

    @Test
    fun `says no folder was chosen and that the folder cannot be read`() {
        assertEquals(Ps2BiosPreparation.Failed(Ps2BiosProblem.NoFolder), prepare(null) { error("not read") })
        assertEquals(
            Ps2BiosPreparation.Failed(Ps2BiosProblem.FolderUnreadable),
            prepare(Ps2BiosScan.Unreachable) {
                error("not read")
            },
        )
    }

    @Test
    fun `uses the BIOS of an earlier game while the folder cannot be read`() {
        biosDir.mkdirs()
        File(biosDir, SCRATCH_PREFIX + "cut.bin").writeBytes(ByteArray(PS2_BIOS_MIN_BYTES))
        val cutOnly = prepare(Ps2BiosScan.Unreachable) { error("not read") }
        File(biosDir, "scph70004.bin").writeBytes(ByteArray(PS2_BIOS_MIN_BYTES))

        assertEquals(Ps2BiosPreparation.Failed(Ps2BiosProblem.FolderUnreadable), cutOnly)
        assertEquals(Ps2BiosPreparation.Ready, prepare(Ps2BiosScan.Unreachable) { error("not read") })
    }

    @Test
    fun `names the reason of the only file when it is refused`() {
        val only = file("scph10000.bin", Ps2BiosCheck.Refused(Ps2BiosRefusal.Ps1Bios))

        assertEquals(
            Ps2BiosPreparation.Failed(Ps2BiosProblem.OnlyRefused("scph10000.bin", Ps2BiosRefusal.Ps1Bios)),
            prepare(scanOf(only)) { error("not read") },
        )
    }

    @Test
    fun `asks for a BIOS file when there is none or several refused ones`() {
        val refused = Ps2BiosCheck.Refused(Ps2BiosRefusal.Damaged)

        assertEquals(Ps2BiosPreparation.Failed(Ps2BiosProblem.NoneFound), prepare(scanOf()) { error("not read") })
        assertEquals(
            Ps2BiosPreparation.Failed(Ps2BiosProblem.NoneFound),
            prepare(scanOf(file("a.bin", refused), file("b.bin", refused))) { error("not read") },
        )
        assertTrue(File(biosDir.path).let { !it.exists() || it.list()!!.isEmpty() })
    }

    @Test
    fun `leaves the BIOS already in the folder of the core alone when the folder has none`() {
        biosDir.mkdirs()
        File(biosDir, "kept.bin").writeBytes(ByteArray(5 * MIB))

        prepare(scanOf()) { error("not read") }

        assertTrue(File(biosDir, "kept.bin").exists())
    }

    @Test
    fun `counts the PlayStation 2 once, found when one file is good and required missing otherwise`() {
        val lines = emptyList<BiosLine>()
        val oneGood =
            scanOf(
                good("a.bin", "02.00", Ps2Zone.Europe),
                good("b.bin", "02.50", Ps2Zone.Europe),
                file("c.bin", Ps2BiosCheck.Refused(Ps2BiosRefusal.Damaged)),
            )

        assertEquals(BiosCounts(1, 0), biosCounts(lines, oneGood))
        assertEquals(BiosCounts(0, 1), biosCounts(lines, scanOf()))
        assertEquals(
            BiosCounts(0, 1),
            biosCounts(lines, scanOf(file("c.bin", Ps2BiosCheck.Refused(Ps2BiosRefusal.Damaged)))),
        )
        assertEquals(BiosCounts(0, 1), biosCounts(lines, Ps2BiosScan.Unreachable))
        assertEquals(BiosCounts(0, 0), biosCounts(lines, null))
    }

    @Test
    fun `leaves out folders nested deeper than any library`() {
        val tree =
            treeWith(
                "a/".repeat(20) + "scph10001.7z" to ByteArray(1),
                "b/".repeat(200) + "scph10002.7z" to ByteArray(1),
            )

        assertEquals(listOf("scph10001.7z"), listed(Ps2BiosScanner {}.scan(tree)).map { it.name })
    }
}
