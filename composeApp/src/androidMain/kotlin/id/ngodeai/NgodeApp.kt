package id.ngodeai

import android.content.Context
import id.ngodeai.engine.CrashGuard

/**
 * Application class v0.3.3: CrashGuard + AppLog ter-install di
 * attachBaseContext — fase PALING awal proses, sebelum Activity/Compose.
 * (Sebelumnya hanya di Activity.onCreate → crash fase awal tak terlog.)
 */
class NgodeApp : android.app.Application() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        runCatching { CrashGuard.install(this) }
            .onFailure { android.util.Log.e("NgodeApp", "crashguard gagal: ${it.message}") }
    }
}
