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
import id.ngodeai.data.model.ModelInfo
import id.ngodeai.data.model.PingResult
import id.ngodeai.storage.nowMs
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
            header("Authorization", "Bearer $key")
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

    /** GET /models → hasil mentah (JSON string); error dilempar. */
    suspend fun fetchModelsRaw(apiKey: String, baseUrl: String): String = withContext(Dispatchers.Default) {
        val res = client.get(GatewayApi.trimBase(baseUrl) + "/models") {
            header("Authorization", "Bearer $apiKey")
        }
        val body = res.bodyAsText()
        require(res.status.value in 200..299) { "HTTP ${res.status.value}: ${body.take(200)}" }
        body
    }

    /** Daftar model ternormalisasi dari settings aktif. */
    suspend fun models(settings: NgodeSettings): List<ModelInfo> {
        val creds = credentials(settings) ?: error("API key belum diisi")
        val raw = fetchModelsRaw(creds.apiKey, creds.baseUrl)
        return GatewayApiParserOnly().parseModels(raw)
    }

    /** Ukur latensi HTTP (GET /models). */
    suspend fun ping(settings: NgodeSettings): PingResult {
        val creds = credentials(settings) ?: return PingResult(false, 0, "API key belum diisi")
        val t0 = nowMs()
        return try {
            val res = client.get(GatewayApi.trimBase(creds.baseUrl) + "/models") {
                header("Authorization", "Bearer ${creds.apiKey}")
            }
            PingResult(
                ok = res.status.value in 200..299,
                ms = nowMs() - t0,
                error = if (res.status.value in 200..299) null else "HTTP ${res.status.value}",
            )
        } catch (e: Exception) {
            PingResult(ok = false, ms = nowMs() - t0, error = e.message ?: "jaringan gagal")
        }
    }

    /** Pasangan (apiKey, baseUrl) sesuai provider; null bila belum lengkap. */
    fun credentials(settings: NgodeSettings): ProviderCreds? = when (settings.provider) {
        "ngodeai" ->
            if (settings.ngodeaiApiKey.isBlank()) null
            else ProviderCreds(settings.ngodeaiApiKey, NgodeConfigWriter.NGODEAI_BASE_URL)
        "custom" ->
            if (settings.customApiKey.isBlank() || settings.customBaseUrl.isBlank()) null
            else ProviderCreds(settings.customApiKey, settings.customBaseUrl)
        else -> null
    }
