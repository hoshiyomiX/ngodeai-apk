package id.ngodeai.data

import id.ngodeai.data.model.NgodeSettings
import id.ngodeai.storage.KeyValueStorage

/** Load/save NgodeSettings ke KeyValueStorage (kunci flat). */
class SettingsRepository(private val storage: KeyValueStorage) {

    fun load(): NgodeSettings = NgodeSettings(
        provider = storage.getString(K.PROVIDER, "ngodeai"),
        model = storage.getString(K.MODEL, "ngodeai/deepseek-v4-pro"),
        projectDir = storage.getString(K.PROJECT_DIR, "/sdcard"),
        ngodeaiApiKey = storage.getString(K.NGODEAI_KEY),
        customApiKey = storage.getString(K.CUSTOM_KEY),
        customBaseUrl = storage.getString(K.CUSTOM_BASE),
    )

    fun save(s: NgodeSettings) {
        storage.putString(K.PROVIDER, s.provider)
        storage.putString(K.MODEL, s.model)
        storage.putString(K.PROJECT_DIR, s.projectDir)
        storage.putString(K.NGODEAI_KEY, s.ngodeaiApiKey)
        storage.putString(K.CUSTOM_KEY, s.customApiKey)
        storage.putString(K.CUSTOM_BASE, s.customBaseUrl)
    }

    object K {
        const val PROVIDER = "provider"
        const val MODEL = "model"
        const val PROJECT_DIR = "projectDir"
        const val NGODEAI_KEY = "ngodeai_key"
        const val CUSTOM_KEY = "custom_key"
        const val CUSTOM_BASE = "custom_base"
    }
}
