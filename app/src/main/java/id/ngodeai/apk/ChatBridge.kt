package id.ngodeai.apk

import android.webkit.WebView
import androidx.annotation.Keep
import org.json.JSONObject
import kotlin.concurrent.thread

/**
 * Jembatan JavaScript (UI chat) ⇄ native.
 * Diekspos ke WebView sebagai `window.NgodeAI`.
 *
 * Kontrak JSON:
 *   sendPrompt(prompt, projectDir)  -> {"ok":true,"output":"..."} | {"ok":false,"error":"..."}
 *   bootstrap()                     -> {"ok":true,"message":"..."}
 *   isBootstrapped()                -> {"ok":true,"ready":true|false,"message":"..."}
 *   saveSettings(json)              -> {"ok":true}
 *   loadSettings()                  -> {"ok":true,"settings":{...}}
 *   cancel()                        -> {"ok":true}
 */
@Keep
class ChatBridge(private val activity: android.app.Activity, private val webView: WebView) {

    private val settings = SettingsStore(activity)
    private val session by lazy { ProotSession(activity) }
    @Volatile private var running: Thread? = null

    private fun emit(js: String) {
        activity.runOnUiThread { webView.evaluateJavascript(js, null) }
    }

    private fun emitEvent(name: String, payload: String) {
        emit("window.dispatchEvent(new CustomEvent('$name', {detail: $payload}))")
    }

    /** Dipanggil UI saat user mengirim pesan. */
    @android.webkit.JavascriptInterface
    fun sendPrompt(promptJson: String): String {
        val req = JSONObject(promptJson)
        val prompt = req.optString("prompt")
        val projectDir = req.optString("projectDir", "/sdcard").ifBlank { "/sdcard" }
        val cfg = settings.load()

        // Bootstrap otomatis sekali di awal
        if (!BootstrapManager.isInstalled(activity)) {
            try {
                BootstrapManager.install(activity)
            } catch (e: Exception) {
                return err("Bootstrap gagal: ${e.message}")
            }
        }

        val thread = thread(start = true) {
            try {
                val out = session.runPrompt(prompt, projectDir, cfg)
                emitEvent("ngodeai:response", JSONObject().put("ok", true).put("output", out).toString())
            } catch (e: Exception) {
                emitEvent("ngodeai:response", err("CLI error: ${e.message}"))
            } finally {
                running = null
            }
        }
        running = thread
        return JSONObject().put("ok", true).put("queued", true).toString()
    }

    /** Pasang runtime (rootfs + binary) dari assets bila belum ada. */
    @android.webkit.JavascriptInterface
    fun bootstrap(): String = try {
        val msg = BootstrapManager.install(activity)
        JSONObject().put("ok", true).put("message", msg).toString()
    } catch (e: Exception) {
        err("Bootstrap gagal: ${e.message}")
    }

    @android.webkit.JavascriptInterface
    fun isBootstrapped(): String = try {
        JSONObject()
            .put("ok", true)
            .put("ready", BootstrapManager.isInstalled(activity))
            .put("message", if (BootstrapManager.isInstalled(activity)) "ready" else "runtime belum terpasang")
            .toString()
    } catch (e: Exception) {
        err(e.message ?: "error")
    }

    @android.webkit.JavascriptInterface
    fun saveSettings(json: String): String = try {
        settings.save(JSONObject(json))
        JSONObject().put("ok", true).toString()
    } catch (e: Exception) {
        err(e.message ?: "error")
    }

    @android.webkit.JavascriptInterface
    fun loadSettings(): String = try {
        JSONObject().put("ok", true).put("settings", settings.load()).toString()
    } catch (e: Exception) {
        err(e.message ?: "error")
    }

    /** Batalkan proses CLI yang sedang berjalan (dipanggil dari thread JS). */
    @android.webkit.JavascriptInterface
    fun cancel(): String {
        session.cancel()
        return JSONObject().put("ok", true).toString()
    }

    /** Lepaskan resource (dipanggil MainActivity saat destroy). */
    fun shutdown() {
        session.cancel()
    }

    private fun err(message: String) =
        JSONObject().put("ok", false).put("error", message).toString()
}
