package id.ngodeai.di

import id.ngodeai.data.DirectHttpEngine
import id.ngodeai.storage.AndroidKeyValueStorage
import id.ngodeai.storage.AndroidPlatformInfo
import id.ngodeai.storage.KeyValueStorage
import id.ngodeai.storage.PlatformInfo
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

/** Actual androidMain: OkHttp engine + SharedPreferences. */
actual object AppGraph {
    actual val httpClient: HttpClient by lazy { HttpClient(OkHttp) }
    actual val storage: KeyValueStorage by lazy { AndroidKeyValueStorage(appContext!!) }
    actual val platform: PlatformInfo by lazy { AndroidPlatformInfo() }
    actual val httpEngine: DirectHttpEngine by lazy { DirectHttpEngine(httpClient) }

    // diset oleh MainActivity.onCreate sebelum Compose render
    @Volatile var appContext: android.content.Context? = null
        private set

    actual fun init(context: Any?) { appContext = (context as android.content.Context).applicationContext }
}
