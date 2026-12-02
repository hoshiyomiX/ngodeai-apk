package id.ngodeai.data

import id.ngodeai.data.model.ModelInfo
import id.ngodeai.data.model.PingResult
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/**
 * HTTP langsung ke gateway OpenAI-compatible (ngodeai.net atau custom).
 * Tax wrapper tipis atas Ktor di commonMain; dipakai DirectHttpEngine.
 */
class GatewayApi(private val client: HttpClient) {

    /** GET {baseUrl}/models → daftar model ternormalisasi. */
    suspend fun models(apiKey: String, baseUrl: String): Result<List<ModelInfo>> =
        withContext(Dispatchers.Default) {
            runCatching {
                val res = client.get(trimBase(baseUrl) + "/models") {
                    header("Authorization", "Bearer $apiKey")
                }
                val body = res.bodyAsText()
                require(res.status.value in 200..299) { "HTTP ${res.status.value}: ${body.take(200)}" }
                parseModels(body)
            }
        }

    /** Ukur latensi HTTP pertama (GET /models ringan). */
    suspend fun ping(apiKey: String, baseUrl: String): PingResult {
        val t0 = System.currentTimeMillis()
        return try {
            val res = client.get(trimBase(baseUrl) + "/models") {
                header("Authorization", "Bearer $apiKey")
            }
            PingResult(ok = res.status.value in 200..299, ms = System.currentTimeMillis() - t0,
                error = if (res.status.value in 200..299) null else "HTTP ${res.status.value}")
        } catch (e: Exception) {
            PingResult(ok = false, ms = System.currentTimeMillis() - t0, error = e.message)
        }
    }

    fun parseModels(body: String): List<ModelInfo> {
        val data = Json.parseToJsonElement(body).jsonObject["data"]?.jsonArray ?: return emptyList()
        return data.mapNotNull { el ->
            val m = el.jsonObject
            val id = m["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val pricing = m["pricing_usd"]?.jsonObject
            val costIn = pricing?.get("input")?.jsonPrimitive?.doubleOrNull ?: 0.0
            ModelInfo(
                id = id,
                name = m["name"]?.jsonPrimitive?.content ?: id,
                plan = m["plan_class"]?.jsonPrimitive?.content ?: "standard",
                tier = m["route_tier"]?.jsonPrimitive?.content ?: "shared",
                active = (m["status"]?.jsonPrimitive?.content ?: "active") == "active",
                ctx = m["context_window"]?.jsonPrimitive?.intOrNull ?: 0,
                costIn = costIn,
                costOut = pricing?.get("output")?.jsonPrimitive?.doubleOrNull ?: 0.0,
                free = id.endsWith(":free") || costIn == 0.0,
            )
        }
    }

    companion object {
        fun trimBase(b: String) = b.trim().trimEnd('/')
    }
}
