package id.ngodeai.viewmodel

import id.ngodeai.data.ChatHttpApi
import id.ngodeai.data.GatewayApi
import id.ngodeai.data.SettingsRepository
import id.ngodeai.data.model.ModelInfo
import id.ngodeai.data.model.NgodeSettings
import id.ngodeai.data.model.PingResult
import id.ngodeai.storage.nowMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Settings VM (K3): ping dot 30 dtk + latensi; daftar model + filter.
 */
class SettingsViewModel(
    private val settings: SettingsRepository,
    private val chatApi: ChatHttpApi,
    private val scope: CoroutineScope,
) {

    private val _state = MutableStateFlow(settings.load())
    val state: StateFlow<NgodeSettings> = _state

    private val _ping = MutableStateFlow<PingResult?>(null)
    val ping: StateFlow<PingResult?> = _ping

    private val _models = MutableStateFlow<List<ModelInfo>>(emptyList())
    val models: StateFlow<List<ModelInfo>> = _models

    private val _modelsError = MutableStateFlow<String?>(null)
    val modelsError: StateFlow<String?> = _modelsError

    private var pingJob: Job? = null

    fun startPingLoop() {
        pingJob?.cancel()
        pingJob = scope.launch {
            while (isActive) {
                pingOnce()
                delay(30_000)
            }
        }
    }

    fun pingOnce() {
        scope.launch { _ping.value = chatApi.ping(_state.value) }
    }

    fun reloadModels() {
        scope.launch {
            try {
                _models.value = chatApi.models(_state.value)
                    .getOrThrow()
                    .filter { it.active }
                    .sortedWith(compareByDescending<ModelInfo> { it.free }.thenBy { it.name })
                _modelsError.value = null
            } catch (e: Exception) {
                _modelsError.value = e.message ?: "gagal memuat model"
            }
        }
    }

    fun save(s: NgodeSettings) {
        settings.save(s)
        _state.value = s
        pingOnce()
        reloadModels()
    }
}
