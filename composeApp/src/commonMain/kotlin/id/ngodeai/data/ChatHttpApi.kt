package id.ngodeai.data

import id.ngodeai.data.model.NgodeSettings
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.header
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.contentType
import io.ktor.http.ContentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Chat non-streaming via HTTP (OpenAI-compatible). Tax diperluas di K4. */
class ChatHttpApi(private val client: HttpClient) {

    /** Kirim prompt → (content, latencyMs). */
    suspend fun chat(
        settings: NgodeSettings,
        prompt: String,
        baseUrlOverride: String? = null,
        apiKeyOverride: String? = null,
    ): Pair<String, Long> = withContext(Dispatchers.Default) {
        val base = baseUrlOverride ?: when (settings.provider) {
            "ngodeai" -> NgodeConfigWriter.NGODEAI_BASE_URL
            "custom" -> settings.customBaseUrl
            else -> error("provider tidak dikenal: ${settings.provider}")
        }
        val key = apiKeyOverride ?: when (settings.provider) {
            "ngodeai" -> settings.ngodeaiApiKey
            "custom" -> settings.customApiKey
            else -> error("provider tidak dikenal")
        }
        val t0 = currentTimeMs()
        val res = client.post(ChatRequestBuilder.url(base)) {
            contentType(ContentType.Application.Json)
            io.ktor.client.request.header("Authorization", "Bearer $key")
            setBody(ChatRequestBuilder.body(modelOr(settings), prompt))
        }
        val body = res.bodyAsText()
        val ms = currentTimeMs() - t0
        require(res.status.value in 200..299) { "HTTP ${res.status.value}: ${body.take(220)}" }
        val content = extractContent(body)
        content to ms
    }

    fun modelOr(s: NgodeSettings): String = s.model.ifBlank { "ngodeai/deepseek-v4-pro" }

    /** Ambil choices[0].message.content tanpa data class penuh. */
    fun extractContent(body: String): String {
        val root = Json.parseToJsonElement(body) as? kotlinx.serialization.json.JsonObject
            ?: error("respons bukan JSON")
        val choices = root["choices"] as? kotlinx.serialization.json.JsonArray ?: error("choices kosong")
        val first = choices.firstOrNull() as? kotlinx.serialization.json.JsonObject ?: error("choices[0] hilang")
        val msg = first["message"] as? kotlinx.serialization.json.JsonObject ?: error("message hilang")
        return (msg["content"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: ""
    }

    private fun currentTimeMs(): Long = id.ngodeai.storage.nowMs()
}
