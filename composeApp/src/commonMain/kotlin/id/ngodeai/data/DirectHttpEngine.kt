package id.ngodeai.data

import id.ngodeai.data.model.ChatMessage
import id.ngodeai.data.model.ModelInfo
import id.ngodeai.data.model.NgodeSettings
import id.ngodeai.data.model.PingResult
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.contentType
import io.ktor.http.ContentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Pilihan provider aktif (baseUrl+key) dari settings. */
data class ProviderCreds(val apiKey: String, val baseUrl: String)

/**
 * Chat engine HTTP langsung (tanpa proot): chat instan sejak detik pertama.
 * Completions non-stream (upstream CLI juga non-stream di v0.6).
 */
class DirectHttpEngine(private val client: HttpClient) {

    private val parser = GatewayApiParserOnly()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun chat(
        settings: NgodeSettings,
        history: List<ChatMessage>,
        prompt: String,
    ): Result<String> = withContext(Dispatchers.Default) {
        runCatching {
            val creds = credentials(settings)
                ?: error("API key belum diisi (pengaturan → provider)")
            val res = client.post(GatewayApi.trimBase(creds.baseUrl) + "/chat/completions") {
                header("Authorization", "Bearer ${creds.apiKey}")
                contentType(ContentType.Application.Json)
                setBody(
                    buildJsonObject {
                        put("model", settings.model.ifBlank { "ngodeai/deepseek-v4-pro" })
                        put("messages", buildJsonArray {
                            for (m in history.filter { it.role != "error" }.takeLast(12)) {
                                add(buildJsonObject {
                                    put("role", m.role)
                                    put("content", m.content)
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
            parseChat(body)
        }
    }

    fun parseChat(body: String): String {
        val root = Json.parseToJsonElement(body).jsonObject
        val choices = root["choices"]?.jsonArray ?: error("respons tanpa choices")
        val first = choices.firstOrNull()?.jsonObject ?: error("choices kosong")
        val msg = first["message"]?.jsonObject ?: error("choice tanpa message")
        return msg["content"]?.jsonPrimitive?.content ?: ""
    }

    suspend fun models(settings: NgodeSettings): Result<List<ModelInfo>> {
        val creds = credentials(settings) ?: return Result.failure(IllegalStateException("API key belum diisi"))
        return runCatching { parser.parseModels(fetchModelsRaw(creds.apiKey, creds.baseUrl)) }
    }

    suspend fun fetchModelsRaw(apiKey: String, baseUrl: String): String =
        withContext(Dispatchers.Default) {
            val res = client.get(GatewayApi.trimBase(baseUrl) + "/models") {
                header("Authorization", "Bearer $apiKey")
            }
            val body = res.bodyAsText()
            require(res.status.value in 200..299) { "HTTP ${res.status.value}: ${body.take(200)}" }
            body
        }

    suspend fun ping(settings: NgodeSettings): PingResult {
        val creds = credentials(settings) ?: return PingResult(false, 0, "API key belum diisi")
        val t0 = System.currentTimeMillis()
        return try {
            val res = client.get(GatewayApi.trimBase(creds.baseUrl) + "/models") {
                header("Authorization", "Bearer ${creds.apiKey}")
            }
            PingResult(ok = res.status.value in 200..299, ms = System.currentTimeMillis() - t0,
                error = if (res.status.value in 200..299) null else "HTTP ${res.status.value}")
        } catch (e: Exception) {
            PingResult(ok = false, ms = System.currentTimeMillis() - t0, error = e.message)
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
