package dev.neolao.omniretro.rom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphicsApiTest {
    @Test
    fun `offers a choice for the GameCube core only`() {
        val offered = Core.entries.filter { graphicsApisOf(it).size > 1 }
        assertEquals(listOf(Core.DOLPHIN), offered)
    }

    @Test
    fun `uses OpenGL ES until Vulkan is chosen`() {
        assertEquals(GraphicsApi.OPENGL_ES, chosenGraphicsApiOf(Core.DOLPHIN, storedId = null))
        assertEquals(GraphicsApi.VULKAN, chosenGraphicsApiOf(Core.DOLPHIN, storedId = GraphicsApi.VULKAN.id))
    }

    @Test
    fun `uses OpenGL ES for an unknown choice or a core that does not offer it`() {
        assertEquals(GraphicsApi.OPENGL_ES, chosenGraphicsApiOf(Core.DOLPHIN, storedId = "metal"))
        assertEquals(GraphicsApi.OPENGL_ES, chosenGraphicsApiOf(Core.PPSSPP, storedId = GraphicsApi.VULKAN.id))
    }

    @Test
    fun `draws the PlayStation 2 cores with Vulkan only, whatever was stored`() {
        for (core in listOf(Core.ARMSX2, Core.PCEE2)) {
            assertEquals(core.id, listOf(GraphicsApi.VULKAN), graphicsApisOf(core))
            assertEquals(core.id, GraphicsApi.VULKAN, chosenGraphicsApiOf(core, storedId = null))
            assertEquals(core.id, GraphicsApi.VULKAN, chosenGraphicsApiOf(core, storedId = GraphicsApi.OPENGL_ES.id))
        }
    }

    @Test
    fun `stores nothing for the default of the core and the id of another choice`() {
        assertNull(storedGraphicsApiOf(Core.DOLPHIN, GraphicsApi.OPENGL_ES))
        assertEquals("vulkan", storedGraphicsApiOf(Core.DOLPHIN, GraphicsApi.VULKAN))
        assertNull(storedGraphicsApiOf(Core.ARMSX2, GraphicsApi.VULKAN))
    }

    @Test
    fun `what a pick stores gives that choice back for every core`() {
        for (core in Core.entries) {
            for (api in graphicsApisOf(core)) {
                assertEquals(core.id, api, chosenGraphicsApiOf(core, storedGraphicsApiOf(core, api)))
            }
        }
    }

    @Test
    fun `a core falls back to OpenGL ES after a Vulkan failure only when it offers it`() {
        assertTrue(fallsBackToOpenGlEs(Core.DOLPHIN))
        assertFalse(fallsBackToOpenGlEs(Core.ARMSX2))
        assertFalse(fallsBackToOpenGlEs(Core.PCEE2))
    }

    @Test
    fun `shows Vulkan for the GameCube core when it draws with Vulkan`() {
        assertEquals(GraphicsApi.VULKAN, graphicsApiShown(Core.DOLPHIN, vulkanActive = true))
    }

    @Test
    fun `shows OpenGL ES for the GameCube core when Vulkan is not in use`() {
        assertEquals(GraphicsApi.OPENGL_ES, graphicsApiShown(Core.DOLPHIN, vulkanActive = false))
    }

    @Test
    fun `shows no API for a console without a choice`() {
        assertNull(graphicsApiShown(Core.PPSSPP, vulkanActive = false))
        assertNull(graphicsApiShown(Core.ARMSX2, vulkanActive = true))
    }

    @Test
    fun `shows no API when the core gives no answer`() {
        assertNull(graphicsApiShown(Core.DOLPHIN, vulkanActive = null))
    }

    @Test
    fun `tells the API in use from the core answer`() {
        assertEquals(GraphicsApi.VULKAN, graphicsApiInUse(vulkanActive = true))
        assertEquals(GraphicsApi.OPENGL_ES, graphicsApiInUse(vulkanActive = false))
    }
}
