package dev.neolao.omniretro.rom

/** ADR 059. [label] is a brand name, never translated. */
enum class GraphicsApi(
    val id: String,
    val label: String,
) {
    OPENGL_ES("opengl_es", "OpenGL ES"),
    VULKAN("vulkan", "Vulkan"),
}

private val VULKAN_CORES = setOf(Core.DOLPHIN)

/** The choices of [core], the default first. */
fun graphicsApisOf(core: Core): List<GraphicsApi> {
    if (core in VULKAN_CORES) {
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

/** What to store for [api]: nothing for the default, so that it is the default again. */
fun storedGraphicsApiOf(api: GraphicsApi): String? {
    if (api == GraphicsApi.OPENGL_ES) {
        return null
    }
    return api.id
}
