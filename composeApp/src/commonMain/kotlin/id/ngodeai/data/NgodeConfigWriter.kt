package id.ngodeai.data

import id.ngodeai.data.model.NgodeSettings
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Susun isi file .ngode.json untuk CLI (ditulis ke data-dir di dalam rootfs,
 * permission 600) — pure function agar mudah diuji.
 *
 * Pemetaan provider:
 *   ngodeai → providers.custom { apiKey, baseUrl = https://llm.ngodeai.net/v1, model }
 *   custom  → providers.custom { apiKey, baseUrl = milik user, model }
 * (CLI memilih providers.custom dengan prioritas tertinggi.)
 */
object NgodeConfigWriter {

    const val NGODEAI_BASE_URL = "https://llm.ngodeai.net/v1"

    fun build(settings: NgodeSettings): String? {
        val apiKey = when (settings.provider) {
            "ngodeai" -> settings.ngodeaiApiKey
            "custom" -> settings.customApiKey
            else -> return null
        }
        if (apiKey.isBlank()) return null
        val baseUrl = when (settings.provider) {
            "ngodeai" -> NGODEAI_BASE_URL
            "custom" -> settings.customBaseUrl.trim().trimEnd('/')
            else -> return null
        }
        if (baseUrl.isBlank()) return null

        val providerJson = buildJsonObject {
            put("apiKey", apiKey)
            put("baseUrl", baseUrl)
            if (settings.model.isNotBlank()) put("model", settings.model)
        }
        val config = buildJsonObject {
            put("providers", JsonObject(mapOf("custom" to providerJson)))
            put("autoCompact", JsonPrimitive(true))
        }
        return config.toString()
    }
}
