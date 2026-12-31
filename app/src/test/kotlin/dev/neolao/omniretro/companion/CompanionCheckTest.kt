package dev.neolao.omniretro.companion

import dev.neolao.omniretro.update.Version
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompanionCheckTest {
    private val release = CompanionRelease(Version(1, 0, 10), "https://example.org/a.companion", 5000)

    private fun check(
        installed: Version,
        latest: CompanionRelease?,
    ) = CompanionCheck("a/b", 42, installed, latest)

    @Test
    fun `a later release is newer, its numbers compared one by one`() {
        assertEquals(release, check(Version(1, 0, 9), release).newer)
    }

    @Test
    fun `the same or an earlier release is not newer`() {
        assertNull(check(Version(1, 0, 10), release).newer)
        assertNull(check(Version(1, 1, 0), release).newer)
        assertNull(check(Version(1, 0, 0), null).newer)
    }

    @Test
    fun `decodes what encode wrote`() {
        for (check in listOf(check(Version(1, 0, 9), release), check(Version(1, 0, 9), null))) {
            assertEquals(check, decodeCompanionCheck(encode(check)))
        }
    }

    @Test
    fun `decodes nothing from null, garbage or an incomplete text`() {
        assertNull(decodeCompanionCheck(null))
        assertNull(decodeCompanionCheck("garbage"))
        assertNull(decodeCompanionCheck("""{"source":"a/b","at":1,"installed":"one"}"""))
        assertNull(decodeCompanionCheck("""{"source":"a/b","at":1,"installed":"1.0.0","version":"1.0.1"}"""))
    }
}
