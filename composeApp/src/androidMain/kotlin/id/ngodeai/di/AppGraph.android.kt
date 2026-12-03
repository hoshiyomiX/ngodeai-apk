package id.ngodeai.di

import id.ngodeai.data.ChatHttpApi
import id.ngodeai.data.SettingsRepository
import id.ngodeai.engine.AppLog
import id.ngodeai.engine.BootstrapManager
import id.ngodeai.engine.ProotCliEngine
import id.ngodeai.storage.AndroidKeyValueStorage
import id.ngodeai.viewmodel.ChatViewModel
import id.ngodeai.viewmodel.SettingsViewModel
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineScope

/** Actual androidMain v0.3.3 — boot-safe, breadcrumb AppLog, tanpa logcat-binary dependency. */
actual object AppGraph {
    @Volatile private var appContext: android.content.Context? = null

    private val httpClient by lazy { HttpClient(OkHttp) }
    private val settingsRepo by lazy { SettingsRepository(AndroidKeyValueStorage(appContext!!)) }
    private val chatApi by lazy { ChatHttpApi(httpClient) }
    private val proot by lazy { ProotCliEngine(appContext!!) }

    actual val platformName: String by lazy {
        runCatching { id.ngodeai.storage.AndroidPlatformInfo().name() }.getOrDefault("Android")
    }

    actual fun init(context: Any?) {
        appContext = (context as android.content.Context).applicationContext
        AppLog.i("AppGraph", "init: context ok")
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
            dumpLogcat = { reason -> runCatching { AppLog.dumpText(reason) }.getOrNull() },
        )
}
