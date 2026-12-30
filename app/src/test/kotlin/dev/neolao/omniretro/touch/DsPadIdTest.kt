package dev.neolao.omniretro.touch

import dev.neolao.omniretro.display.DsLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DsPadIdTest {
    @Test
    fun `each Nintendo DS screen layout has its own pad id with the SNES pad`() {
        val ids = DsLayout.entries.map { dsPadId("nds", it) }
        assertEquals(listOf("nds_stacked", "nds_side", "nds_hybrid", "nds_one"), ids)
        for (id in ids) {
            assertEquals(padOf("snes")!!.map { it.name }, padOf(id)!!.map { it.name })
        }
    }

    @Test
    fun `a Nintendo DS pad id gives back its screen layout and another id gives none`() {
        assertEquals(DsLayout.HYBRID, dsLayoutOfPadId("nds", "nds_hybrid"))
        assertNull(dsLayoutOfPadId("nds", "nds"))
        assertNull(dsLayoutOfPadId("nds", "snes"))
    }
}

class ThreeDsPadIdTest {
    @Test
    fun `each Nintendo 3DS screen layout has its own pad id with the PlayStation pad`() {
        val ids = DsLayout.entries.map { dsPadId("3ds", it) }
        assertEquals(listOf("3ds_stacked", "3ds_side", "3ds_hybrid", "3ds_one"), ids)
        for (id in ids) {
            assertEquals(padOf("3ds")!!.map { it.name }, padOf(id)!!.map { it.name })
        }
    }

    @Test
    fun `a pad id gives back its screen layout only for its own console`() {
        assertEquals(DsLayout.ONE_SCREEN, dsLayoutOfPadId("3ds", "3ds_one"))
        assertNull(dsLayoutOfPadId("nds", "3ds_one"))
        assertNull(dsLayoutOfPadId("3ds", "nds_one"))
        assertNull(dsLayoutOfPadId("3ds", "3ds"))
    }

    @Test
    fun `the triggers of every Nintendo 3DS pad are labelled ZL and ZR`() {
        for (layout in DsLayout.entries) {
            val padId = dsPadId("3ds", layout)
            assertEquals(ButtonFace.Text("ZL"), buttonFace(padId, PadButton.L2))
            assertEquals(ButtonFace.Text("ZR"), buttonFace(padId, PadButton.R2))
            assertEquals(ButtonFace.Text("B"), buttonFace(padId, PadButton.B))
        }
    }
}
