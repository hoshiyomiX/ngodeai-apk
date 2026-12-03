package id.ngodeai.di

import android.util.Log
import id.ngodeai.data.ChatHttpApi
import id.ngodeai.data.SettingsRepository
import id.ngodeai.engine.BootstrapManager
import id.ngodeai.engine.CrashGuard
import id.ngodeai.engine.LogcatRecorder
import id.ngodeai.engine.ProotCliEngine
import id.ngodeai.storage.AndroidKeyValueStorage
import id.ngodeai.storage.AndroidPlatformInfo
import id.ngodeai.storage.KeyValueStorage
import id.ngodeai.storage.PlatformInfo
import id.ngodeai.viewmodel.ChatViewModel
import id.ngodeai.viewmodel.SettingsViewModel
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineScope

/**
 * Actual androidMain v0.3.2 — BOOT-SAFE:
 * init() hanya memasang CrashGuard; semua lainnya lazy + try/catch agar
 * kegagalan non-fatal TIDAK membuat app mati di launch (crash-on-open fix).
 */
actual object AppGraph {
    @Volatile private var appContext: android.content.Context? = null

    private val httpClient by lazy { HttpClient(OkHttp) }
    private val storage: KeyValueStorage by lazy { AndroidKeyValueStorage(appContext!!) }
    private val settingsRepo by lazy { SettingsRepository(storage) }
    private val chatApi by lazy { ChatHttpApi(httpClient) }
    private val proot by lazy { ProotCliEngine(appContext!!) }

    /** null bila logcat tidak bisa jalan (perangkat tertentu) — UI tetap hidup. */
    val logcat: LogcatRecorder? by lazy {
        runCatching { LogcatRecorder.start(appContext!!) }
            .onFailure { Log.w("AppGraph", "logcat off: ${it.message}") }
            .getOrNull()
    }

    actual val platformName: String by lazy {
        runCatching { AndroidPlatformInfo().name() }.getOrDefault("Android")
    }

    actual fun init(context: Any?) {
        appContext = (context as android.content.Context).applicationContext
        // CrashGuard PALING AWAL — harus tidak pernah melempar
        runCatching { CrashGuard.install(appContext!!) }
        // logcat streaming mulai di sini (sekali proses, buffer memori)
        runCatching { logcat }
    }

    actual fun chatViewModel(scope: CoroutineScope): ChatViewModel = ChatViewModel(
        settings = settingsRepo,
        chatApi = chatApi,
        prootEngine = { prompt, dir, s, onFeed ->
            if (!BootstrapManager.isInstalled(appContext!!)) {
                BootstrapManager.install(appContext!!)
            }
            proot.runPrompt(prompt, dir, s, collectFeed = true, onFeed = onFeed)
        },
        isRuntimeReady = { runCatching { BootstrapManager.isInstalled(appContext!!) }.getOrDefault(false) },
        cancelProot = { runCatching { proot.cancel() } },
        scope = scope,
    )

    actual fun settingsViewModel(scope: CoroutineScope): SettingsViewModel =
        SettingsViewModel(
            settings = settingsRepo,
            chatApi = chatApi,
            scope = scope,
            dumpLogcat = { reason -> runCatching { logcat?.dump(reason) }.getOrNull() },
        )
}
