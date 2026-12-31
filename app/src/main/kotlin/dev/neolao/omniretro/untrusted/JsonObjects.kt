package dev.neolao.omniretro.untrusted

import org.json.JSONException
import org.json.JSONObject

/**
 * The JSON object [text] holds. The parser of Android calls itself for each level: text made to exhaust the stack is only
 * bad text here.
 * @throws JSONException when there is none
 */
internal fun jsonObjectOf(text: String): JSONObject {
    try {
        return JSONObject(text)
    } catch (e: StackOverflowError) {
        throw JSONException("too many levels: ${e.javaClass.simpleName}")
    }
}
