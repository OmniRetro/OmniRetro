package dev.neolao.omniretro.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkIdentityTest {
    private val installed = ApkIdentity("dev.neolao.omniretro", "0.33.1", setOf("aa"))
    private val update = installed.copy(versionName = "0.34.0")
    private val announced = Version(0, 34, 0)

    @Test
    fun `accepts the announced version of the same app with the same signature`() {
        assertTrue(isUpdateOf(installed, announced, update))
    }

    @Test
    fun `refuses another app, another signature and another version`() {
        assertFalse(isUpdateOf(installed, announced, update.copy(packageName = "org.example.game")))
        assertFalse(isUpdateOf(installed, announced, update.copy(certificates = setOf("bb"))))
        assertFalse(isUpdateOf(installed, announced, update.copy(certificates = setOf("aa", "bb"))))
        assertFalse(isUpdateOf(installed, announced, update.copy(versionName = "0.33.1")))
        assertFalse(isUpdateOf(installed, announced, update.copy(versionName = "")))
    }

    @Test
    fun `refuses a file Android cannot read, or without a signature`() {
        assertFalse(isUpdateOf(installed, announced, null))
        assertFalse(
            isUpdateOf(installed.copy(certificates = emptySet()), announced, update.copy(certificates = emptySet())),
        )
    }
}
