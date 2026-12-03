package id.ngodeai.data

import id.ngodeai.data.model.ModelInfo
import id.ngodeai.data.model.NgodeSettings
import id.ngodeai.data.model.PingResult
import id.ngodeai.storage.nowMs
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Chat + models + ping via HTTP (OpenAI-compatible). Dipakai chat instan K2/K3. */
class ChatHttpApi(private val client: HttpClient) {

    private val parser = GatewayApiParserOnly()

    /** Kirim prompt → (content, latencyMs). */
    suspend fun chat(settings: NgodeSettings, prompt: String, history: List<Pair<String, String>> = emptyList()): Pair<String, Long> =
        withContext(Dispatchers.Default) {
            val creds = credentials(settings) ?: error("API key belum diisi (pengaturan → provider)")
            val t0 = nowMs()
            val res = client.post(GatewayApi.trimBase(creds.baseUrl) + "/chat/completions") {
                header("Authorization", "Bearer ${creds.apiKey}")
                contentType(ContentType.Application.Json)
                setBody(
                    buildJsonObject {
                        put("model", settings.model.ifBlank { "ngodeai/deepseek-v4-pro" })
                        put("messages", buildJsonArray {
                            for ((role, content) in history.takeLast(12)) {
                                add(buildJsonObject {
                                    put("role", role)
                                    put("content", content)
                                })
                            }
                            add(buildJsonObject {
                                put("role", "user")
                                put("content", prompt)
                            })
                        })
                    }.toString()
                )
            }
            val body = res.bodyAsText()
            require(res.status.value in 200..299) { "HTTP ${res.status.value}: ${body.take(300)}" }
            parseChat(body) to (nowMs() - t0)
        }

    fun parseChat(body: String): String {
        val root = Json.parseToJsonElement(body) as? JsonObject ?: error("respons bukan JSON")
        val choices = root["choices"] as? JsonArray ?: error("choices kosong")
        val first = choices.firstOrNull() as? JsonObject ?: error("choices[0] hilang")
        val msg = first["message"] as? JsonObject ?: error("message hilang")
        return (msg["content"] as? JsonPrimitive)?.content ?: ""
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
        return parser.parseModels(fetchModelsRaw(creds.apiKey, creds.baseUrl))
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
}
