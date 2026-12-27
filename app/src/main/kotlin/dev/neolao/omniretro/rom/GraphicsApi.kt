package dev.neolao.omniretro.rom

/** ADR 059. [label] is a brand name, never translated. */
enum class GraphicsApi(
    val id: String,
    val label: String,
) {
    OPENGL_ES("opengl_es", "OpenGL ES"),
    VULKAN("vulkan", "Vulkan"),
}

private val VULKAN_CHOICE_CORES = setOf(Core.DOLPHIN)

/** The choices of [core], the default first. */
fun graphicsApisOf(core: Core): List<GraphicsApi> {
    if (core in PCSX2_CORES) {
        return listOf(GraphicsApi.VULKAN)
    }
    if (core in VULKAN_CHOICE_CORES) {
        return listOf(GraphicsApi.OPENGL_ES, GraphicsApi.VULKAN)
    }
    return listOf(GraphicsApi.OPENGL_ES)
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
