package id.ngodeai.di

import id.ngodeai.data.DirectHttpEngine
import id.ngodeai.storage.KeyValueStorage
import id.ngodeai.storage.PlatformInfo
import io.ktor.client.HttpClient

/** Actual JVM/desktop (untuk commonTest): in-memory, tanpa Android. */
actual object AppGraph {
    actual val httpClient: HttpClient = HttpClient()
    actual val storage: KeyValueStorage = object : KeyValueStorage {
        private val map = mutableMapOf<String, String>()
        override fun getString(key: String, def: String): String = map[key] ?: def
        override fun putString(key: String, value: String) { map[key] = value }
    }
    actual val platform: PlatformInfo = object : PlatformInfo {
        override fun supportedAbis(): List<String> = listOf("x86_64")
        override fun name(): String = "JVM test"
    }
    actual val httpEngine: DirectHttpEngine = DirectHttpEngine(httpClient)
    actual fun init(context: Any?) { /* no-op di JVM */ }
}
