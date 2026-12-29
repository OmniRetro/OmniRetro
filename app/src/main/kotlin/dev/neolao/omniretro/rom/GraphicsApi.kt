package dev.neolao.omniretro.rom

/** ADR 059 and 077. [label] is a brand name, never translated. */
enum class GraphicsApi(
    val id: String,
    val label: String,
) {
    OPENGL_ES("opengl_es", "OpenGL ES"),
    VULKAN("vulkan", "Vulkan"),
}

private val VULKAN_CHOICE_CORES = setOf(Core.DOLPHIN, Core.FLYCAST)

/** The choices of [core], the default first. */
fun graphicsApisOf(core: Core): List<GraphicsApi> {
    if (core in PCSX2_CORES) {
        return listOf(GraphicsApi.VULKAN)
    }
    if (core == Core.AZAHAR) {
        return listOf(GraphicsApi.VULKAN, GraphicsApi.OPENGL_ES)
    }
    if (core in VULKAN_CHOICE_CORES) {
        return listOf(GraphicsApi.OPENGL_ES, GraphicsApi.VULKAN)
    }
    return listOf(GraphicsApi.OPENGL_ES)
}

/** Whether the player chooses the API of [core]. */
fun offersGraphicsApiChoice(core: Core): Boolean = graphicsApisOf(core).size > 1

/** The API a game of [core] draws with: the [chosen] one, but OpenGL ES when [vulkanSupported] is false and the core runs with it. */
fun graphicsApiUsed(
    core: Core,
    chosen: GraphicsApi,
    vulkanSupported: Boolean,
): GraphicsApi {
    if (chosen == GraphicsApi.VULKAN && !vulkanSupported && fallsBackToOpenGlEs(core)) {
        return GraphicsApi.OPENGL_ES
    }
    return chosen
}

/** Whether the player picked Vulkan for [core] on a device that cannot use it. Where Vulkan is the default, nobody picked it. */
fun isVulkanChoiceRefused(
    core: Core,
    chosen: GraphicsApi,
    vulkanSupported: Boolean,
): Boolean {
    val vulkanIsDefault = graphicsApisOf(core).first() == GraphicsApi.VULKAN
    return chosen == GraphicsApi.VULKAN && !vulkanIsDefault && !vulkanSupported
}

/** The API to show for a game of [core]: only where the player chooses, the one in use ([vulkanActive], null if unknown). */
fun graphicsApiShown(
    core: Core,
    vulkanActive: Boolean?,
): GraphicsApi? {
    if (!offersGraphicsApiChoice(core) || vulkanActive == null) {
        return null
    }
    return graphicsApiInUse(vulkanActive)
}

/** The API a core draws with when [vulkanActive] says whether it uses Vulkan. */
fun graphicsApiInUse(vulkanActive: Boolean): GraphicsApi {
    if (vulkanActive) {
        return GraphicsApi.VULKAN
    }
    return GraphicsApi.OPENGL_ES
}

/** The choice whose id is [storedId] when [core] offers it, else the default. */
fun chosenGraphicsApiOf(
    core: Core,
    storedId: String?,
): GraphicsApi {
    val offered = graphicsApisOf(core)
    return offered.firstOrNull { it.id == storedId } ?: offered.first()
}

/** What to store for [api] of [core]: nothing for the default, so that it is the default again. */
fun storedGraphicsApiOf(
    core: Core,
    api: GraphicsApi,
): String? {
    if (api == graphicsApisOf(core).first()) {
        return null
    }
    return api.id
}

/** Whether a game of [core] still starts, with OpenGL ES, after Vulkan did not work. */
fun fallsBackToOpenGlEs(core: Core): Boolean = GraphicsApi.OPENGL_ES in graphicsApisOf(core)

internal const val THREE_DS_GRAPHICS_API_OPTION = "citra_graphics_api"

/** The core options that tell [core] to draw with [api]: the 3DS core draws with Vulkan unless it is told `OpenGL`. */
fun graphicsApiCoreOptions(
    core: Core,
    api: GraphicsApi,
): Map<String, String> {
    if (core != Core.AZAHAR) {
        return emptyMap()
    }
    if (api == GraphicsApi.VULKAN) {
        return mapOf(THREE_DS_GRAPHICS_API_OPTION to "Vulkan")
    }
    return mapOf(THREE_DS_GRAPHICS_API_OPTION to "OpenGL")
}
