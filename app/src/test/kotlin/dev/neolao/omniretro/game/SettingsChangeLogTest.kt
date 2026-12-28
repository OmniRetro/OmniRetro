package dev.neolao.omniretro.game

import dev.neolao.omniretro.report.SettingChange
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsChangeLogTest {
    private val resolution = "Resolution (res)"
    private val filter = "Picture"

    @Test
    fun `the first look sets the starting point and changes nothing`() {
        val log = SettingsChangeLog()
        log.look(0, mapOf(resolution to "1x"))
        assertEquals(emptyList<SettingChange>(), log.changes)
    }

    @Test
    fun `a value that stays the same is not a change`() {
        val log = SettingsChangeLog()
        log.look(0, mapOf(resolution to "1x"))
        log.look(30, mapOf(resolution to "1x"))
        assertEquals(emptyList<SettingChange>(), log.changes)
    }

    @Test
    fun `a value that changed is kept with the second, the name and both values`() {
        val log = SettingsChangeLog()
        log.look(0, mapOf(resolution to "3x", filter to "sharp"))
        log.look(83, mapOf(resolution to "1x", filter to "sharp"))
        assertEquals(listOf(SettingChange(83, resolution, "3x", "1x")), log.changes)
    }

    @Test
    fun `each change is compared with the last look, so a change back is kept too`() {
        val log = SettingsChangeLog()
        log.look(0, mapOf(filter to "sharp"))
        log.look(10, mapOf(filter to "crt"))
        log.look(20, mapOf(filter to "crt"))
        log.look(30, mapOf(filter to "sharp"))
        assertEquals(
            listOf(SettingChange(10, filter, "sharp", "crt"), SettingChange(30, filter, "crt", "sharp")),
            log.changes,
        )
    }

    @Test
    fun `several changes at one look keep the order of the settings`() {
        val log = SettingsChangeLog()
        log.look(0, linkedMapOf(resolution to "1x", filter to "sharp"))
        log.look(5, linkedMapOf(resolution to "2x", filter to "crt"))
        assertEquals(listOf(resolution, filter), log.changes.map { it.name })
    }

    @Test
    fun `a setting that is not in both looks is not a change`() {
        val log = SettingsChangeLog()
        log.look(0, mapOf(resolution to "1x"))
        log.look(5, mapOf(filter to "crt"))
        assertEquals(emptyList<SettingChange>(), log.changes)
    }
}
