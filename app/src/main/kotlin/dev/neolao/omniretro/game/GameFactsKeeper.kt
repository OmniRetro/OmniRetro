package dev.neolao.omniretro.game

import dev.neolao.omniretro.options.CoreOption
import dev.neolao.omniretro.report.GameFacts
import dev.neolao.omniretro.rom.graphicsApiInUse

/**
 * Keeps the facts of the running game for the crash report and hands them to [trace] each time they are read again: after
 * the load, the first image and when the game comes back from the pause, where options and display change. What the core does not
 * answer keeps its last value.
 */
class GameFactsKeeper(
    private val trace: GameTrace,
    private val session: CoreSession,
    libraryFile: String,
    graphicsApiChosen: String,
) {
    private var facts =
        GameFacts(
            launchId = trace.launchId,
            launchedAtMillis = trace.launchedAtMillis,
            libraryFile = libraryFile,
            graphicsApiChosen = graphicsApiChosen,
        )
    private var declared: List<CoreOption> = emptyList()
    private var current: Map<String, String> = emptyMap()

    init {
        // Written before the core answers anything: a game that stops while it loads still says which core it ran.
        trace.writeFacts(facts)
    }

    /** Reads the core again and writes the facts; the settings of the game screen are given by the caller. */
    suspend fun refresh(
        picture: String,
        rewindOn: Boolean,
        refreshRateHz: Float,
    ) {
        var next = facts.copy(picture = picture, rewindOn = rewindOn, refreshRateHz = refreshRateHz)
        val core = session.coreFacts()
        if (core != null) {
            next =
                next.copy(
                    engineName = core.name,
                    engineVersion = core.version,
                    announcedFramesPerSecond = core.framesPerSecond.takeIf { it > 0 },
                )
        }
        val vulkanActive = session.isVulkanActive()
        if (vulkanActive != null) {
            next = next.copy(graphicsApiUsed = graphicsApiInUse(vulkanActive).label)
        }
        val variables = session.variables()
        if (variables.isNotEmpty()) {
            declared = declaredOptions(variables)
            current = currentValues(variables)
        }
        facts = next.copy(options = changedOptions(declared, current))
        trace.writeFacts(facts)
    }

    /** The text of a change of option [key] to [value]: its label and the value it had at the last reading. */
    fun optionChangeText(
        key: String,
        value: String,
    ): String {
        val label = declared.firstOrNull { it.key == key }?.label ?: key
        val before = current[key] ?: "default"
        current = current + (key to value)
        return optionChangedEvent(label, key, before, value)
    }
}
