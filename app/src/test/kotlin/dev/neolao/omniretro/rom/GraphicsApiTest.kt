package dev.neolao.omniretro.rom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun `stores nothing for the default`() {
        assertNull(storedGraphicsApiOf(GraphicsApi.OPENGL_ES))
        assertEquals("vulkan", storedGraphicsApiOf(GraphicsApi.VULKAN))
    }
}
