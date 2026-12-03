package id.ngodeai.di

import id.ngodeai.data.ChatHttpApi
import id.ngodeai.data.SettingsRepository
import id.ngodeai.storage.KeyValueStorage
import id.ngodeai.storage.PlatformInfo
import id.ngodeai.viewmodel.ChatViewModel
import id.ngodeai.viewmodel.SettingsViewModel
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope

/** Actual JVM/desktop (test): in-memory, tanpa proot/logcat. */
actual object AppGraph {
    private val map = mutableMapOf<String, String>()
    private val kv = object : KeyValueStorage {
        override fun getString(key: String, def: String): String = map[key] ?: def
        override fun putString(key: String, value: String) { map[key] = value }
    }
    private val platform = object : PlatformInfo {
        override fun supportedAbis(): List<String> = listOf("x86_64")
        override fun name(): String = "JVM test"
    }
    private val settingsRepo = SettingsRepository(kv)
    private val chatApi = ChatHttpApi(HttpClient())

    actual val platformName: String = platform.name()
    actual fun init(context: Any?) { /* no-op */ }

    actual fun chatViewModel(scope: CoroutineScope): ChatViewModel = ChatViewModel(
        settings = settingsRepo,
        chatApi = chatApi,
        prootEngine = { _, _, _, _ -> error("proot tidak tersedia di JVM test") },
        isRuntimeReady = { false },
        cancelProot = {},
        scope = scope,
    )

    actual fun settingsViewModel(scope: CoroutineScope): SettingsViewModel =
        SettingsViewModel(settings = settingsRepo, chatApi = chatApi, scope = scope) // tanpa dumpLogcat
}
