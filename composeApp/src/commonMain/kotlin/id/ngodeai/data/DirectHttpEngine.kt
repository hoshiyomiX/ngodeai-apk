package id.ngodeai.data

import id.ngodeai.data.model.ModelInfo
import id.ngodeai.data.model.NgodeSettings
import id.ngodeai.data.model.PingResult
import io.ktor.client.HttpClient

/**
 * Chat engine via HTTP langsung (tanpa proot): chat instan sejak detik pertama.
 * (K1: models + ping dulu; chat completions streaming menyusul di K2.)
 */
class DirectHttpEngine(private val client: HttpClient) {

    private val api = GatewayApi(client)

    suspend fun models(settings: NgodeSettings): Result<List<ModelInfo>> {
        val (key, base) = credentials(settings) ?: return Result.failure(IllegalStateException("API key belum diisi"))
        return api.models(key, base)
    }

    suspend fun ping(settings: NgodeSettings): PingResult {
        val (key, base) = credentials(settings) ?: return PingResult(false, 0, "API key belum diisi")
        return api.ping(key, base)
    }

    /** Pasangan (apiKey, baseUrl) sesuai provider; null bila belum lengkap. */
    fun credentials(settings: NgodeSettings): Pair<String, String>? {
        return when (settings.provider) {
            "ngodeai" ->
                if (settings.ngodeaiApiKey.isBlank()) null
                else settings.ngodeaiApiKey to NgodeConfigWriter.NGODEAI_BASE_URL
            "custom" ->
                if (settings.customApiKey.isBlank() || settings.customBaseUrl.isBlank()) null
                else settings.customApiKey to settings.customBaseUrl
            else -> null
        }
    }
}
