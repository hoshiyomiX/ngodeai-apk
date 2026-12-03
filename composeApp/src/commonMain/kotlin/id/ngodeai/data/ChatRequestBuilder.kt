package id.ngodeai.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Pembangun request chat (pure, testable). */
object ChatRequestBuilder {

    fun url(baseUrl: String): String = GatewayUrl.trimBase(baseUrl) + "/chat/completions"

    fun body(model: String, prompt: String): String = buildJsonObject {
        put("model", model)
        put("messages", buildJsonArray {
            add(buildJsonObject {
                put("role", "user")
                put("content", prompt)
            })
        })
    }.toString()
}
