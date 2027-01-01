package dev.neolao.omniretro.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    @Test
    fun `parses a tag with the v prefix`() {
        assertEquals(Version(0, 3, 12), Version.parse("v0.3.12"))
    }

    @Test
    fun `parses a number without the prefix`() {
        assertEquals(Version(1, 0, 0), Version.parse("1.0.0"))
    }

    @Test
    fun `rejects a pre-release suffix`() {
        assertNull(Version.parse("v0.3.0-rc.1"))
    }

    @Test
    fun `rejects a missing or extra part`() {
        assertNull(Version.parse("v0.3"))
        assertNull(Version.parse("v0.3.0.1"))
    }

    @Test
    fun `rejects text that is not digits`() {
        assertNull(Version.parse(""))
        assertNull(Version.parse("latest"))
        assertNull(Version.parse("v1.x.0"))
        assertNull(Version.parse("v-1.0.0"))
        assertNull(Version.parse(" v1.0.0"))
    }

    @Test
    fun `rejects a part too large for an int`() {
        assertNull(Version.parse("v99999999999.0.0"))
    }

    @Test
    fun `compares parts as numbers not as text`() {
        assertTrue(Version(0, 10, 0) > Version(0, 9, 9))
        assertTrue(Version(1, 0, 0) > Version(0, 99, 99))
        assertTrue(Version(0, 0, 10) > Version(0, 0, 9))
    }

    @Test
    fun `prints major minor patch`() {
        assertEquals("0.3.12", Version(0, 3, 12).toString())
    }

    @Test
    fun `reads and prints the version of a trial`() {
        assertEquals(Version(0, 35, 0, trial = 5), Version.parseTrial("0.35.0-essai-5"))
        assertEquals("0.35.0-essai-5", Version(0, 35, 0, trial = 5).toString())
    }

    @Test
    fun `a trial is read from nothing else`() {
        for (text in listOf(
            "0.35.0",
            "essai-themes-4",
            "0.35.0-essai-",
            "0.35.0-essai-0",
            "0.35.0-essai-x",
            "0.35.0-essai-99999999999",
        )) {
            assertNull(text, Version.parseTrial(text))
        }
        assertNull(Version.parse("0.35.0-essai-5"))
    }

    @Test
    fun `a later trial, or a trial of a later version, is newer`() {
        assertTrue(Version(0, 35, 0, trial = 10) > Version(0, 35, 0, trial = 9))
        assertTrue(Version(0, 36, 0, trial = 1) > Version(0, 35, 0, trial = 9))
    }

    @Test
    fun `an app is named by its final or its trial version`() {
        assertEquals(Version(0, 35, 0), versionOf("0.35.0"))
        assertEquals(Version(0, 35, 0, trial = 5), versionOf("0.35.0-essai-5"))
        assertNull(versionOf("dev"))
    }
}
