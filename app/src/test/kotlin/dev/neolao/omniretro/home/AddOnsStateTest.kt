package dev.neolao.omniretro.home

import dev.neolao.omniretro.rom.CiaKind
import dev.neolao.omniretro.save.CiaInstall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class AddOnsStateTest {
    @Test
    fun `an installed kind says whether it replaced one`() {
        assertEquals(
            AddOnsNotice.Added(CiaKind.DLC, replaced = false),
            noticeOf(CiaInstall.Installed(CiaKind.DLC), false),
        )
        assertEquals(
            AddOnsNotice.Added(CiaKind.UPDATE, replaced = true),
            noticeOf(CiaInstall.Installed(CiaKind.UPDATE), true),
        )
    }

    @Test
    fun `each refusal has its own notice`() {
        val results =
            listOf(
                CiaInstall.Encrypted to AddOnsNotice.Encrypted,
                CiaInstall.AnotherGame to AddOnsNotice.AnotherGame,
                CiaInstall.IsGame to AddOnsNotice.IsGame,
                CiaInstall.OtherKind to AddOnsNotice.OtherKind,
                CiaInstall.Damaged to AddOnsNotice.Damaged,
                CiaInstall.NotEnoughRoom(300, 100) to AddOnsNotice.NotEnoughRoom(300, 100),
                CiaInstall.Failed(IOException("secret path")) to AddOnsNotice.Failed,
            )

        for ((result, notice) in results) {
            assertEquals(notice, noticeOf(result, false))
        }
    }

    @Test
    fun `a cancelled installation says nothing`() {
        assertNull(noticeOf(CiaInstall.Cancelled, false))
    }

    @Test
    fun `an installation or a removal makes the state busy`() {
        assertEquals(false, AddOnsState().busy)
        assertEquals(true, AddOnsState("3ds:1", AddOnsProgress("", 0, 0)).busy)
        assertEquals(true, AddOnsState("3ds:1", removing = true).busy)
        assertEquals(false, AddOnsState("3ds:1", notice = AddOnsNotice.Damaged).busy)
    }

    @Test
    fun `the progress and the notice belong to the game that has them`() {
        val state = AddOnsState("3ds:1", AddOnsProgress("a.cia", 5, 10), AddOnsNotice.Damaged)

        assertEquals(AddOnsProgress("a.cia", 5, 10), state.progressFor("3ds:1"))
        assertEquals(AddOnsNotice.Damaged, state.noticeFor("3ds:1"))
        assertNull(state.progressFor("3ds:2"))
        assertNull(state.noticeFor("3ds:2"))
    }

    @Test
    fun `the fraction done is zero while the total is not known`() {
        assertEquals(0.5f, AddOnsProgress("a.cia", 5, 10).fraction, 0f)
        assertEquals(0f, AddOnsProgress("a.cia", 0, 0).fraction, 0f)
    }
}
