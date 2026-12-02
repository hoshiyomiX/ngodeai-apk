package id.ngodeai.apk

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Menyusun dan menjalankan perintah:
 *   proot -0 -r <rootfs> <binds> /usr/bin/env -u LD_PRELOAD … \
 *     ngodeai -c <projectDir> -p <prompt>
 * di dalam rootfs Ubuntu (tanpa root).
 *
 * Provider "ngodeai" (utama): ditulis ke providers.custom CLI
 * (prioritas tertinggi) dengan baseUrl https://llm.ngodeai.net/v1.
 */
class ProotSession(private val ctx: Context) {

    @Volatile private var currentProcess: Process? = null

    /** Jalankan satu prompt ke CLI (mode non-interaktif). Blokir; panggil dari worker thread. */
    fun runPrompt(prompt: String, projectDir: String, cfg: JSONObject, onChunk: ((String) -> Unit)? = null): String {
        val rt = BootstrapManager.runtimeDir(ctx)
        val rootfs = File(rt, "rootfs")
        BootstrapManager.ensureRootfsDirs(rootfs)

        val proot = File(rt, "proot")
        val ngodeai = File(rt, "ngodeai")
        require(proot.exists() && ngodeai.exists()) { "runtime belum lengkap (proot/ngodeai hilang)" }

        writeNgodeConfig(rootfs, cfg)

        val cmd = mutableListOf(
            proot.absolutePath,
            "-0",                       // anggap root di dalam rootfs
            "-r", rootfs.absolutePath,
            // bind penting agar CLI bisa akses project, DNS, dan device
            "-b", "/sdcard:/sdcard",
            "-b", "${rootfs.absolutePath}/dev:/dev",
            "-b", "${rootfs.absolutePath}/proc:/proc",
            "-b", "${rootfs.absolutePath}/sys:/sys",
            "-b", "${ctx.cacheDir.absolutePath}:/tmp",
            "-w", projectDir,           // working dir di dalam rootfs
            "/usr/bin/env", "-u", "LD_PRELOAD",
            "HOME=/root", "TMPDIR=/tmp", "PATH=/usr/local/bin:/usr/bin:/bin",
        )

        // Env API key juga (ketahanan bila config file gagal dibaca)
        for (key in ENV_KEYS) {
            val v = cfg.optString(key, "")
            if (v.isNotBlank()) cmd.add("$key=$v")
        }

        cmd.add(ngodeai.absolutePath)
        cmd.add("-c")
        cmd.add(projectDir)
        cmd.add("-p")
        cmd.add(prompt)

        Log.i(TAG, "menjalankan proot (prompt ${prompt.length} char)")
        val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
        currentProcess = proc

        val out = StringBuilder()
        val reader = Thread {
            proc.inputStream.bufferedReader().forEachLine { line ->
                out.appendLine(line)
                onChunk?.invoke(line)
            }
        }.apply { isDaemon = true; start() }

        return try {
            val code = proc.waitFor()
            reader.join(5_000)
            val text = out.toString().ifBlank { "(tanpa keluaran)" }
            if (code == 0) text
            else throw IllegalStateException("CLI exit $code:\n${text.takeLast(2000)}")
        } finally {
            currentProcess = null
        }
    }

    /**
     * Tulis config global CLI ($HOME/.ngodeai/.ngode.json) ke dalam rootfs
     * sebelum proses proot dijalankan, berdasar pengaturan user.
     *
     * Provider "ngodeai" → providers.custom (prioritas tertinggi CLI):
     *   { "apiKey", "baseUrl": "https://llm.ngodeai.net/v1", "model" }
     */
    private fun writeNgodeConfig(rootfs: File, cfg: JSONObject) {
        val provider = cfg.optString("provider", "ngodeai").ifBlank { "ngodeai" }
        val config = JSONObject()

        when (provider) {
            "ngodeai" -> {
                val apiKey = cfg.optString("NGODEAI_API_KEY", "")
                if (apiKey.isBlank()) return // biarkan config lama
                config.put("providers", JSONObject().put("custom", JSONObject()
                    .put("apiKey", apiKey)
                    .put("baseUrl", cfg.optString("NGODEAI_BASE_URL", DEFAULT_BASE_URL))
                    .put("model", cfg.optString("model", "").ifBlank { DEFAULT_MODEL })
                ))
            }
            "anthropic", "openai", "gemini", "custom" -> {
                val keyField = when (provider) {
                    "openai" -> "OPENAI_API_KEY"
                    "gemini" -> "GEMINI_API_KEY"
                    "custom" -> "CUSTOM_API_KEY"
                    else -> "ANTHROPIC_API_KEY"
                }
                val apiKey = cfg.optString(keyField, "")
                if (apiKey.isBlank()) return
                val pj = JSONObject().put("apiKey", apiKey)
                cfg.optString("model", "").takeIf { it.isNotBlank() }?.let { pj.put("model", it) }
                cfg.optString("baseUrl", "").takeIf { it.isNotBlank() }?.let { pj.put("baseUrl", it) }
                config.put("providers", JSONObject().put(provider, pj))
            }
            else -> return
        }
        config.put("autoCompact", true)

        val dir = File(rootfs, "root/.ngodeai")
        dir.mkdirs()
        File(dir, ".ngode.json").writeText(config.toString())
    }

    /** Hentikan proses CLI yang berjalan. */
    fun cancel() {
        currentProcess?.destroy()
    }

    companion object {
        private const val TAG = "ProotSession"
        const val DEFAULT_BASE_URL = "https://llm.ngodeai.net/v1"
        const val DEFAULT_MODEL = "ngodeai/deepseek-v4-pro"

        val ENV_KEYS = listOf(
            "NGODEAI_API_KEY", "ANTHROPIC_API_KEY", "OPENAI_API_KEY",
            "GEMINI_API_KEY", "CUSTOM_API_KEY",
        )

        /**
         * Ambil daftar model dari gateway (OpenAI-compatible). Dipanggil dari
         * ChatBridge (worker thread). Mengembalikan JSON string berformat:
         * {"ok":true,"models":[{id,name,plan,tier,free,active,ctx,costIn,costOut}]}
         */
        fun fetchModels(apiKey: String, baseUrl: String): String {
            return try {
                val conn = URL("$baseUrl/models").openConnection() as HttpURLConnection
                conn.connectTimeout = 10_000
                conn.readTimeout = 20_000
                conn.setRequestProperty("Authorization", "Bearer $apiKey")
                conn.setRequestProperty("Accept", "application/json")
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.readText() ?: ""
                if (code !in 200..299) {
                    return JSONObject().put("ok", false)
                        .put("error", "HTTP $code: ${body.take(300)}").toString()
                }
                val root = JSONObject(body)
                val data = root.optJSONArray("data") ?: JSONArray()
                val models = JSONArray()
                for (i in 0 until data.length()) {
                    val m = data.optJSONObject(i) ?: continue
                    val id = m.optString("id")
                    val pricing = m.optJSONObject("pricing_usd")
                    val costIn = pricing?.optDouble("input", 0.0) ?: 0.0
                    val costOut = pricing?.optDouble("output", 0.0) ?: 0.0
                    models.put(JSONObject()
                        .put("id", id)
                        .put("name", m.optString("name", id))
                        .put("plan", m.optString("plan_class", "standard"))
                        .put("tier", m.optString("route_tier", "shared"))
                        .put("free", id.endsWith(":free") || costIn == 0.0)
                        .put("active", m.optString("status", "active") == "active")
                        .put("ctx", m.optInt("context_window", 0))
                        .put("costIn", costIn)
                        .put("costOut", costOut)
                    )
                }
                JSONObject().put("ok", true).put("models", models).toString()
            } catch (e: Exception) {
                JSONObject().put("ok", false).put("error", e.message ?: "gagal fetch").toString()
            }
        }

        /**
         * Ping gateway: ukur latensi (ms) sampai respons HTTP pertama.
         * {"ok":true,"ms":123} | {"ok":false,"error":"...","ms":...}
         */
        fun pingProvider(apiKey: String, baseUrl: String): String {
            val t0 = System.currentTimeMillis()
            return try {
                val conn = URL("$baseUrl/models").openConnection() as HttpURLConnection
                conn.connectTimeout = 6_000
                conn.readTimeout = 10_000
                conn.setRequestProperty("Authorization", "Bearer $apiKey")
                // GET /models ringan; cukup untuk mengukur reachability + latensi
                val code = conn.responseCode
                val ms = System.currentTimeMillis() - t0
                JSONObject().put("ok", code in 200..299)
                    .put("ms", ms)
                    .put("error", if (code in 200..299) JSONObject.NULL else "HTTP $code")
                    .toString()
            } catch (e: Exception) {
                JSONObject().put("ok", false)
                    .put("ms", System.currentTimeMillis() - t0)
                    .put("error", e.message ?: "jaringan gagal")
                    .toString()
            }
        }
    }
}
