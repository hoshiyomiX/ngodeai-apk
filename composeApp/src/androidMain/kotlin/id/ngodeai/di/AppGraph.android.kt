package id.ngodeai.di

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
 * Actual androidMain (v0.3.1): OkHttp + SharedPreferences + ProotCliEngine +
 * LogcatRecorder (streaming sejak init) + CrashGuard.
 */
actual object AppGraph {
    @Volatile private var appContext: android.content.Context? = null

    private val httpClient by lazy { HttpClient(OkHttp) }
    private val storage: KeyValueStorage by lazy { AndroidKeyValueStorage(appContext!!) }
    private val settingsRepo by lazy { SettingsRepository(storage) }
    private val chatApi by lazy { ChatHttpApi(httpClient) }
    private val proot by lazy { ProotCliEngine(appContext!!) }

    /** Logcat streaming mulai di init() — sekali proses, buffer memori. */
    private val logcat by lazy { LogcatRecorder.start(appContext!!) }

    actual val platformName: String by lazy { AndroidPlatformInfo().name() }

    actual fun init(context: Any?) {
        appContext = (context as android.content.Context).applicationContext
        CrashGuard.install(appContext!!)   // auto-save crash log
        logcat                              // mulai rekam sejak app dibuka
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
        isRuntimeReady = { BootstrapManager.isInstalled(appContext!!) },
        cancelProot = { proot.cancel() },
        scope = scope,
    )

    actual fun settingsViewModel(scope: CoroutineScope): SettingsViewModel =
        SettingsViewModel(
            settings = settingsRepo,
            chatApi = chatApi,
            scope = scope,
            dumpLogcat = { reason -> logcat.dump(reason) },
        )
}
