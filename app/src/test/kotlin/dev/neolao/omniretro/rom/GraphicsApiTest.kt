package dev.neolao.omniretro.rom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphicsApiTest {
    @Test
    fun `offers a choice for the GameCube, Dreamcast and 3DS cores only`() {
        val offered = Core.entries.filter { graphicsApisOf(it).size > 1 }
        assertEquals(listOf(Core.DOLPHIN, Core.FLYCAST, Core.AZAHAR), offered)
    }

    @Test
    fun `uses OpenGL ES until Vulkan is chosen`() {
        assertEquals(GraphicsApi.OPENGL_ES, chosenGraphicsApiOf(Core.DOLPHIN, storedId = null))
        assertEquals(GraphicsApi.VULKAN, chosenGraphicsApiOf(Core.DOLPHIN, storedId = GraphicsApi.VULKAN.id))
    }

    @Test
    fun `draws the Dreamcast core with OpenGL ES until Vulkan is chosen, and again when Vulkan does not work`() {
        assertEquals(GraphicsApi.OPENGL_ES, chosenGraphicsApiOf(Core.FLYCAST, storedId = null))
        assertEquals(GraphicsApi.VULKAN, chosenGraphicsApiOf(Core.FLYCAST, storedId = GraphicsApi.VULKAN.id))
        assertEquals(GraphicsApi.OPENGL_ES, graphicsApiUsed(Core.FLYCAST, GraphicsApi.VULKAN, vulkanSupported = false))
        assertTrue(fallsBackToOpenGlEs(Core.FLYCAST))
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
    fun `the 3DS core draws with Vulkan until OpenGL ES is chosen`() {
        assertEquals(listOf(GraphicsApi.VULKAN, GraphicsApi.OPENGL_ES), graphicsApisOf(Core.AZAHAR))
        assertEquals(GraphicsApi.VULKAN, chosenGraphicsApiOf(Core.AZAHAR, storedId = null))
        assertEquals(GraphicsApi.OPENGL_ES, chosenGraphicsApiOf(Core.AZAHAR, storedId = GraphicsApi.OPENGL_ES.id))
        assertNull(storedGraphicsApiOf(Core.AZAHAR, GraphicsApi.VULKAN))
        assertEquals("opengl_es", storedGraphicsApiOf(Core.AZAHAR, GraphicsApi.OPENGL_ES))
        assertTrue(fallsBackToOpenGlEs(Core.AZAHAR))
    }

    @Test
    fun `the 3DS core is always told the API chosen, named as it spells it`() {
        assertEquals(
            mapOf("citra_graphics_api" to "Vulkan"),
            graphicsApiCoreOptions(Core.AZAHAR, GraphicsApi.VULKAN),
        )
        assertEquals(
            mapOf("citra_graphics_api" to "OpenGL"),
            graphicsApiCoreOptions(Core.AZAHAR, GraphicsApi.OPENGL_ES),
        )
    }

    @Test
    fun `no other core is told an API`() {
        for (core in Core.entries - Core.AZAHAR) {
            assertEquals(core.id, emptyMap<String, String>(), graphicsApiCoreOptions(core, GraphicsApi.VULKAN))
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

    @Test
    fun `uses OpenGL ES for a stored Vulkan choice on a device without Vulkan when the core runs with it`() {
        assertEquals(GraphicsApi.OPENGL_ES, graphicsApiUsed(Core.AZAHAR, GraphicsApi.VULKAN, vulkanSupported = false))
        assertEquals(GraphicsApi.OPENGL_ES, graphicsApiUsed(Core.DOLPHIN, GraphicsApi.VULKAN, vulkanSupported = false))
    }

    @Test
    fun `keeps the stored choice when the device does Vulkan`() {
        assertEquals(GraphicsApi.VULKAN, graphicsApiUsed(Core.AZAHAR, GraphicsApi.VULKAN, vulkanSupported = true))
        assertEquals(GraphicsApi.OPENGL_ES, graphicsApiUsed(Core.AZAHAR, GraphicsApi.OPENGL_ES, vulkanSupported = true))
    }

    @Test
    fun `tells a player who chose Vulkan that the device cannot use it`() {
        for (core in listOf(Core.DOLPHIN, Core.FLYCAST)) {
            assertTrue(core.id, isVulkanChoiceRefused(core, GraphicsApi.VULKAN, vulkanSupported = false))
            assertFalse(core.id, isVulkanChoiceRefused(core, GraphicsApi.VULKAN, vulkanSupported = true))
            assertFalse(core.id, isVulkanChoiceRefused(core, GraphicsApi.OPENGL_ES, vulkanSupported = false))
        }
    }

    @Test
    fun `refuses no choice when Vulkan is the default of the core or its only API`() {
        for (core in listOf(Core.AZAHAR, Core.ARMSX2)) {
            assertFalse(core.id, isVulkanChoiceRefused(core, GraphicsApi.VULKAN, vulkanSupported = false))
        }
    }

    @Test
    fun `keeps Vulkan for a core that has no other API`() {
        assertEquals(GraphicsApi.VULKAN, graphicsApiUsed(Core.ARMSX2, GraphicsApi.VULKAN, vulkanSupported = false))
    }
}
