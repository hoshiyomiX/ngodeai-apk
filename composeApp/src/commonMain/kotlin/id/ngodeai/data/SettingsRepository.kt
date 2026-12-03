package id.ngodeai.data

import id.ngodeai.data.model.NgodeSettings
import id.ngodeai.storage.KeyValueStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Pengaturan app berbasis KeyValueStorage, diekspos sebagai StateFlow. */
class SettingsRepository(private val kv: KeyValueStorage) {

    private val _state = MutableStateFlow(loadOnce())
    val state: StateFlow<NgodeSettings> = _state

    private fun loadOnce(): NgodeSettings = NgodeSettings(
        provider = kv.getString(SettingsRepositoryKeys.PROVIDER, "ngodeai"),
        model = kv.getString(SettingsRepositoryKeys.MODEL, "ngodeai/deepseek-v4-pro"),
        projectDir = kv.getString(SettingsRepositoryKeys.PROJECT_DIR, "/sdcard"),
        ngodeaiApiKey = kv.getString(SettingsRepositoryKeys.NGODEAI_KEY, ""),
        customApiKey = kv.getString(SettingsRepositoryKeys.CUSTOM_KEY, ""),
        customBaseUrl = kv.getString(SettingsRepositoryKeys.CUSTOM_BASE, ""),
    )

    fun load(): NgodeSettings = _state.value

    fun save(s: NgodeSettings) {
        kv.putString(SettingsRepositoryKeys.PROVIDER, s.provider)
        kv.putString(SettingsRepositoryKeys.MODEL, s.model)
        kv.putString(SettingsRepositoryKeys.PROJECT_DIR, s.projectDir)
        kv.putString(SettingsRepositoryKeys.NGODEAI_KEY, s.ngodeaiApiKey)
        kv.putString(SettingsRepositoryKeys.CUSTOM_KEY, s.customApiKey)
        kv.putString(SettingsRepositoryKeys.CUSTOM_BASE, s.customBaseUrl)
        _state.value = s
    }
}

object SettingsRepositoryKeys {
    const val PROVIDER = "provider"
    const val MODEL = "model"
    const val PROJECT_DIR = "projectDir"
    const val NGODEAI_KEY = "NGODEAI_API_KEY"
    const val CUSTOM_KEY = "CUSTOM_API_KEY"
    const val CUSTOM_BASE = "CUSTOM_BASE_URL"
}
