package id.ngodeai.storage

/**
 * Pengaturan app berbasis KeyValueStorage (actual per-platform), diekspos
 * sebagai snapshot data class. K1 versi blocking sederhana; Flow menyusul.
 */
class SettingsRepository(private val kv: KeyValueStorage) {

    fun load(): NgodeSettings = NgodeSettings(
        provider = kv.getString(K.PROVIDER, "ngodeai"),
        model = kv.getString(K.MODEL, "ngodeai/deepseek-v4-pro"),
        projectDir = kv.getString(K.PROJECT_DIR, "/sdcard"),
        ngodeaiApiKey = kv.getString(K.NGODEAI_KEY, ""),
        customApiKey = kv.getString(K.CUSTOM_KEY, ""),
        customBaseUrl = kv.getString(K.CUSTOM_BASE, ""),
    )

    fun save(s: NgodeSettings) {
        kv.putString(K.PROVIDER, s.provider)
        kv.putString(K.MODEL, s.model)
        kv.putString(K.PROJECT_DIR, s.projectDir)
        kv.putString(K.NGODEAI_KEY, s.ngodeaiApiKey)
        kv.putString(K.CUSTOM_KEY, s.customApiKey)
        kv.putString(K.CUSTOM_BASE, s.customBaseUrl)
    }

    object K {
        const val PROVIDER = "provider"
        const val MODEL = "model"
        const val PROJECT_DIR = "projectDir"
        const val NGODEAI_KEY = "NGODEAI_API_KEY"
        const val CUSTOM_KEY = "CUSTOM_API_KEY"
        const val CUSTOM_BASE = "CUSTOM_BASE_URL"
    }
}
