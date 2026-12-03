package id.ngodeai.viewmodel

import id.ngodeai.data.ChatHttpApi
import id.ngodeai.data.SettingsRepository
import id.ngodeai.data.model.ModelInfo
import id.ngodeai.data.model.NgodeSettings
import id.ngodeai.data.model.PingResult
import id.ngodeai.storage.nowMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Settings VM (+L3): state pengaturan, ping dot, models, dan logcat dump.
 */
class SettingsViewModel(
    private val settings: SettingsRepository,
    private val chatApi: ChatHttpApi,
    private val scope: CoroutineScope,
    /** Dump logcat ke file; null di platform tanpa logcat (JVM test). */
    private val dumpLogcat: (reason: String) -> String? = { null },
) {

    private val _state = MutableStateFlow(settings.load())
    val state: StateFlow<NgodeSettings> = _state

    private val _ping = MutableStateFlow<PingResult?>(null)
    val ping: StateFlow<PingResult?> = _ping

    private val _models = MutableStateFlow<List<ModelInfo>>(emptyList())
    val models: StateFlow<List<ModelInfo>> = _models

    private val _modelsError = MutableStateFlow<String?>(null)
    val modelsError: StateFlow<String?> = _modelsError

    private val _dumpResult = MutableStateFlow<String?>(null)
    val dumpResult: StateFlow<String?> = _dumpResult

    private val _dumping = MutableStateFlow(false)
    val dumping: StateFlow<Boolean> = _dumping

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
                    .filter { it.active }
                    .sortedWith(compareByDescending<ModelInfo> { it.free }.thenBy { it.name })
                _modelsError.value = null
            } catch (e: Exception) {
                _modelsError.value = e.message ?: "gagal memuat model"
            }
        }
    }

    /** Tombol manual "dump logcat" — I/O di IO dispatcher, hasil tampil inline. */
    fun dumpLogcatNow() {
        if (_dumping.value) return
        _dumping.value = true
        scope.launch {
            val res = withContext(Dispatchers.IO) { dumpLogcat("manual") }
            _dumpResult.value = res ?: "logcat tidak tersedia di platform ini"
            _dumping.value = false
        }
    }

    fun save(s: NgodeSettings) {
        settings.save(s)
        _state.value = s
        pingOnce()
        reloadModels()
    }
}
