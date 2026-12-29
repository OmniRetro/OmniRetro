package dev.neolao.omniretro.companion

import org.json.JSONArray
import org.json.JSONObject
import kotlin.io.encoding.Base64

private const val HOST_NAME = "OmniRetro"

/** The messages of the companion format sent to a page. */
object CompanionMessages {
    /** The first one. [crc] is the content of the game. */
    fun hello(
        manifest: CompanionManifest,
        console: CompanionConsole,
        crc: Long,
    ): String {
        var byteOrder = "little"
        if (console.isBigEndian) {
            byteOrder = "big"
        }
        val areas = JSONArray()
        for (area in console.areas) {
            areas.put(JSONObject().put("name", area.name).put("at", area.at).put("size", area.size))
        }
        return JSONObject()
            .put("api", COMPANION_API)
            .put("manifest", manifest.json)
            .put("console", console.id)
            .put("crc", "%08X".format(crc))
            .put("byteOrder", byteOrder)
            .put("areas", areas)
            .put("host", HOST_NAME)
            .toString()
    }

    fun answer(
        id: Int,
        bytes: ByteArray = ByteArray(0),
    ): String = JSONObject().put("answer", id).put("data", Base64.encode(bytes)).toString()

    fun refusal(
        id: Int,
        code: RefusalCode,
        reason: String,
    ): String {
        val error = JSONObject().put("code", code.code).put("message", reason)
        return JSONObject().put("answer", id).put("error", error).toString()
    }

    fun watched(
        watched: WatchedBytes,
        frame: Long,
    ): String =
        JSONObject()
            .put("watch", watched.id)
            .put("frame", frame)
            .put("data", Base64.encode(watched.bytes))
            .toString()

    fun running(isRunning: Boolean): String {
        var event = "pause"
        if (isRunning) {
            event = "resume"
        }
        return JSONObject().put("event", event).toString()
    }
}
