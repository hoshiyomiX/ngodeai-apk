package id.ngodeai.di

import id.ngodeai.data.DirectHttpEngine
import id.ngodeai.storage.KeyValueStorage
import id.ngodeai.storage.PlatformInfo
import io.ktor.client.HttpClient

/** Service locator sederhana (tanpa DI framework); diisi actual di androidMain. */
expect object AppGraph {
    val httpClient: HttpClient
    val storage: KeyValueStorage
    val platform: PlatformInfo
    val httpEngine: DirectHttpEngine
    fun init(context: Any?)
}
