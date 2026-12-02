package id.ngodeai.apk

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Simpanan pengaturan (provider, API key, model, folder proyek).
 * Disimpan di SharedPreferences (namespace aplikasi, tidak terekspos).
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("ngodeai_settings", Context.MODE_PRIVATE)

    /** Muat semua pengaturan sebagai JSONObject. */
    fun load(): JSONObject = JSONObject().apply {
        for ((k, v) in prefs.all) put(k, v?.toString() ?: "")
    }

    /** Simpan pasangan kunci→nilai (key yang tidak ada di json dibiarkan). */
    fun save(json: JSONObject) {
        prefs.edit().apply {
            for (key in KNOWN_KEYS) {
                if (json.has(key)) putString(key, json.optString(key))
            }
        }.apply()
    }

    companion object {
        val KNOWN_KEYS = listOf(
            "provider", "model", "projectDir", "baseUrl",
            "ANTHROPIC_API_KEY", "ANTHROPIC_BASE_URL",
            "OPENAI_API_KEY", "GEMINI_API_KEY", "CUSTOM_API_KEY",
            "NGODEAI_API_KEY", "NGODEAI_BASE_URL",
        )
    }
}
