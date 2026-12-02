package id.ngodeai.storage

import android.content.Context
import android.content.SharedPreferences
import android.os.Build

class AndroidKeyValueStorage(context: Context) : KeyValueStorage {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("ngodeai_settings", Context.MODE_PRIVATE)
    override fun getString(key: String, def: String): String = prefs.getString(key, def) ?: def
    override fun putString(key: String, value: String) { prefs.edit().putString(key, value).apply() }
}

class AndroidPlatformInfo : PlatformInfo {
    override fun supportedAbis(): List<String> = Build.SUPPORTED_ABIS.toList()
    override fun name(): String = "Android ${Build.VERSION.RELEASE} (${Build.SUPPORTED_ABIS.firstOrNull() ?: "?"})"
}
